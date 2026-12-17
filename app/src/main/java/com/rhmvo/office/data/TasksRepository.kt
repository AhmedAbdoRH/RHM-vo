package com.rhmvo.office.data

import android.content.Context
import android.content.SharedPreferences
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.rhmvo.office.model.OfficeUnitHelper
import com.rhmvo.office.model.TaskHelper
import com.rhmvo.office.model.TaskItem
import com.rhmvo.office.model.TaskSeedData
import com.rhmvo.office.model.TaskTrack
import com.rhmvo.office.model.TaskTrackHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class TasksOperationException(
    override val message: String,
    cause: Throwable? = null
) : Exception(message, cause)

data class TasksSnapshot(
    val tasks: List<TaskItem>,
    val tracks: List<TaskTrack>
)

object TasksErrorFormatter {
    fun formatArabicError(err: Throwable): String {
        if (FirestoreBackoffTracker.isResourceExhausted(err) || FirestoreBackoffTracker.isQuotaCoolingDown()) {
            return FirestoreBackoffTracker.formatBackoffMessage()
        }
        val firestoreEx = findFirestoreException(err)
        if (firestoreEx != null) {
            return when (firestoreEx.code) {
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                    FirestoreBackoffTracker.formatBackoffMessage()
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "تعذر الوصول إلى المهام: تحقق من صلاحيات قاعدة البيانات."
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "تعذر الاتصال بقاعدة البيانات، تحقق من الإنترنت."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "انتهت جلسة التحقق، أعد المحاولة."
                else -> {
                    val raw = firestoreEx.message.orEmpty()
                    if (raw.contains("429") || raw.contains("quota", ignoreCase = true)) {
                        FirestoreBackoffTracker.formatBackoffMessage()
                    } else {
                        "تعذر تحديث المهام، تحقق من الاتصال وحاول مرة أخرى."
                    }
                }
            }
        }
        val msg = err.message.orEmpty()
        if (msg.contains("429") || msg.contains("quota", ignoreCase = true) ||
            msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true)
        ) {
            return FirestoreBackoffTracker.formatBackoffMessage()
        }
        return "تعذر حفظ التغيير في المهام، تحقق من الاتصال وحاول مرة أخرى."
    }

    private fun findFirestoreException(err: Throwable?): FirebaseFirestoreException? {
        var current = err
        var depth = 0
        while (current != null && depth < 6) {
            if (current is FirebaseFirestoreException) return current
            current = current.cause
            depth++
        }
        return null
    }
}

class TasksRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val taskPrefs: SharedPreferences =
        appContext.getSharedPreferences(TASKS_PREFS_NAME, Context.MODE_PRIVATE)
    private val seedMutex = Mutex()
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private val sessionStore = SessionStore(appContext)
    private val lastKnownCache = LastKnownTasksCache(appContext.noBackupFilesDir)
    private var cacheGeneration = 0L
    private var snapshotUsername: String? = null

    // Persistent local cache enabled via OfficeFirestoreProvider
    private val firestore: FirebaseFirestore by lazy {
        OfficeFirestoreProvider.getFirestore(appContext)
    }

    // Exactly ONE listener for the tasks collection per process
    private var tasksRegistration: ListenerRegistration? = null
    private var observingJob: Job? = null
    private var backoffRetryJob: Job? = null
    private val hadObserverError = AtomicBoolean(false)

    @Volatile
    private var activeUsername: String? = null

    private val _tasksSnapshotFlow = MutableStateFlow<TasksSnapshot?>(null)
    val tasksSnapshotFlow: StateFlow<TasksSnapshot?> = _tasksSnapshotFlow.asStateFlow()

    private val _errorFlow = MutableStateFlow<String?>(null)
    val errorFlow: StateFlow<String?> = _errorFlow.asStateFlow()

    // Shared AI on/off flag, kept in the reserved document tasks/ai_state.
    // Missing document means enabled, so both phones behave as before until the first toggle.
    private val _aiEnabled = MutableStateFlow(true)
    val aiEnabled: StateFlow<Boolean> = _aiEnabled.asStateFlow()
    private var aiStateRegistration: ListenerRegistration? = null

    init {
        FirestoreBackoffTracker.addForegroundListener {
            onAppForeground()
        }
    }

    private fun onAppForeground() {
        val usernameToResume = synchronized(lock) {
            val username = activeUsername ?: return
            if (tasksRegistration != null || observingJob?.isActive == true) {
                return
            }
            if (FirestoreBackoffTracker.isQuotaCoolingDown()) {
                if (FirestoreBackoffTracker.shouldScheduleAutoRetry()) {
                    scheduleBackoffReconnectLocked(username)
                }
                null
            } else {
                username
            }
        }
        if (usernameToResume != null && !FirestoreBackoffTracker.isAutoRetryPaused()) {
            startObserving(usernameToResume)
        }
    }

    fun isSeededLocally(): Boolean =
        taskPrefs.getBoolean(KEY_TASKS_SEEDED, false)

    private fun markSeededLocally() {
        taskPrefs.edit().putBoolean(KEY_TASKS_SEEDED, true).apply()
    }

    fun signOut() {
        stopObserving(clearData = true)
        synchronized(lock) { lastKnownCache.clear() }
        runCatching {
            OfficeFirestoreProvider.getFirebaseAuth(appContext).signOut()
        }
    }

    /**
     * Seeds initial tasks ONLY when the server collection is verified empty via the single listener,
     * never from cache, never after an error, and with zero extra `get()` calls.
     */
    private suspend fun seedInitialTasksOnEmptyServer(
        username: String,
        fromCache: Boolean,
        hadErrorSnapshot: Boolean
    ) {
        if (fromCache || hadErrorSnapshot || hadObserverError.get()) return
        if (isSeededLocally()) return
        seedMutex.withLock {
            if (fromCache || hadErrorSnapshot || hadObserverError.get()) return
            if (isSeededLocally()) return
            if (FirestoreBackoffTracker.isQuotaCoolingDown() ||
                FirestoreBackoffTracker.isAutoRetryPaused() ||
                FirestoreBackoffTracker.consecutiveFailuresCount() > 0
            ) {
                return
            }
            val existingTasks = _tasksSnapshotFlow.value?.tasks.orEmpty()
            if (existingTasks.isNotEmpty()) {
                markSeededLocally()
                return
            }
            try {
                OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
                val collectionRef = firestore.collection(TASKS_COLLECTION)
                val seedEntries = TaskSeedData.initialTasks

                val batch = firestore.batch()
                for (entry in seedEntries) {
                    val docRef = collectionRef.document(entry.id)
                    val data = hashMapOf<String, Any>(
                        FIELD_TEXT to entry.text,
                        FIELD_DONE to false,
                        FIELD_STARRED to entry.starred,
                        FIELD_ORDER to entry.order,
                        FIELD_CREATED_AT to FieldValue.serverTimestamp()
                    )
                    batch.set(docRef, data)
                }
                batch.commit().awaitResult()
                markSeededLocally()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                hadObserverError.set(true)
                if (FirestoreBackoffTracker.isResourceExhausted(e)) {
                    FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown()
                }
            }
        }
    }

    /**
     * Starts exactly ONE snapshot listener for the tasks collection per process.
     * Subsequent calls or tab switches will NOT re-attach or re-query.
     */
    fun startObservingAiState() {
        synchronized(lock) {
            if (aiStateRegistration != null) return
            aiStateRegistration = firestore.collection(TASKS_COLLECTION)
                .document(AI_STATE_DOC_ID)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) return@addSnapshotListener
                    if (snapshot == null) return@addSnapshotListener
                    if (!snapshot.exists()) {
                        _aiEnabled.value = true
                        return@addSnapshotListener
                    }
                    _aiEnabled.value = snapshot.getBoolean(FIELD_AI_ENABLED) ?: true
                }
        }
    }

    fun stopObservingAiState() {
        synchronized(lock) {
            aiStateRegistration?.remove()
            aiStateRegistration = null
            _aiEnabled.value = true
        }
    }

    suspend fun setAiEnabled(username: String, enabled: Boolean): Result<Unit> = executeWrite(username) {
        firestore.collection(TASKS_COLLECTION)
            .document(AI_STATE_DOC_ID)
            .set(
                hashMapOf<String, Any>(
                    FIELD_AI_ENABLED to enabled,
                    FIELD_TEXT to if (enabled) "ai_on" else "ai_off",
                    FIELD_UPDATED_AT to FieldValue.serverTimestamp(),
                    FIELD_UPDATED_BY to username
                )
            )
            .awaitResult()
        _aiEnabled.value = enabled
    }

    fun startObserving(username: String, forceManual: Boolean = false) {
        synchronized(lock) {
            if (activeUsername == username && (tasksRegistration != null || observingJob?.isActive == true)) {
                // Exactly ONE listener per process — do not recreate
                return
            }
            if (snapshotUsername != username) {
                _tasksSnapshotFlow.value = null
                snapshotUsername = username
            }
            if (!forceManual &&
                (FirestoreBackoffTracker.isQuotaCoolingDown() || FirestoreBackoffTracker.isAutoRetryPaused())
            ) {
                activeUsername = username
                _errorFlow.value = FirestoreBackoffTracker.formatBackoffMessage()
                restoreLastKnownIfMissing(username)
                if (FirestoreBackoffTracker.shouldScheduleAutoRetry()) {
                    scheduleBackoffReconnectLocked(username)
                }
                return
            }
            val attachWait = ATTACH_GUARD_MS - (System.currentTimeMillis() - lastAttachAtMs)
            if (!forceManual && attachWait > 0L) {
                activeUsername = username
                scheduleBackoffReconnectLocked(username, attachWait)
                return
            }
            backoffRetryJob?.cancel()
            backoffRetryJob = null
            stopObservingInternalLocked()
            activeUsername = username
            lastAttachAtMs = System.currentTimeMillis()

            observingJob = repositoryScope.launch {
                val thisJob = coroutineContext[Job]
                try {
                    OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
                    val listenerUid = localAccountUid(username) ?: return@launch
                    synchronized(lock) {
                        if (observingJob !== thisJob ||
                            activeUsername != username ||
                            tasksRegistration != null
                        ) {
                            return@launch
                        }
                        tasksRegistration = firestore.collection(TASKS_COLLECTION)
                            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                                synchronized(lock) {
                                    if (activeUsername != username || observingJob !== thisJob ||
                                        localAccountUid(username) != listenerUid
                                    ) return@addSnapshotListener
                                    if (error != null) {
                                        hadObserverError.set(true)
                                        val isQuota = FirestoreBackoffTracker.isResourceExhausted(error)
                                        if (isQuota) {
                                            FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown()
                                            stopObservingInternalLocked()
                                            scheduleBackoffReconnectLocked(username)
                                            _errorFlow.value = FirestoreBackoffTracker.formatBackoffMessage()
                                            restoreLastKnownIfMissing(username)
                                        } else {
                                            if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                                                error.code == FirebaseFirestoreException.Code.UNAUTHENTICATED
                                            ) {
                                                invalidateLastKnown()
                                            }
                                            _errorFlow.value = TasksErrorFormatter.formatArabicError(error)
                                        }
                                        // Preserve last successful _tasksSnapshotFlow value
                                        return@addSnapshotListener
                                    }
                                    if (snapshot != null) {
                                        val isFromCache = snapshot.metadata.isFromCache
                                        // The Firestore SDK cache is shared by users of this database.
                                        // Do not display it directly after login or account switch.
                                        if (isFromCache) {
                                            restoreLastKnownIfMissing(username)
                                            return@addSnapshotListener
                                        }
                                        FirestoreBackoffTracker.recordSuccess()
                                        _errorFlow.value = null
                                        val taskDocs = snapshot.documents.filterNot { it.id == TRACKS_DOC_ID || it.id == AI_STATE_DOC_ID }
                                        if (!isSeededLocally()) {
                                            if (taskDocs.isNotEmpty()) {
                                                markSeededLocally()
                                            } else if (TaskHelper.shouldAllowSeedingOnSnapshot(
                                                    isSeededLocally = isSeededLocally(),
                                                    taskDocCount = taskDocs.size,
                                                    isFromCache = isFromCache,
                                                    hadError = hadObserverError.get(),
                                                    isQuotaBlocked = FirestoreBackoffTracker.isQuotaCoolingDown() ||
                                                        FirestoreBackoffTracker.isAutoRetryPaused() ||
                                                        FirestoreBackoffTracker.consecutiveFailuresCount() > 0
                                                )
                                            ) {
                                                val errorSnapshotFlag = hadObserverError.get()
                                                repositoryScope.launch {
                                                    seedInitialTasksOnEmptyServer(
                                                        username = username,
                                                        fromCache = isFromCache,
                                                        hadErrorSnapshot = errorSnapshotFlag
                                                    )
                                                }
                                            }
                                        }
                                        val tracksDoc = snapshot.documents.firstOrNull { it.id == TRACKS_DOC_ID }
                                        val tracks = parseTracksDocument(tracksDoc)
                                        val parsed = taskDocs.mapNotNull { doc ->
                                            parseTaskDocument(doc)
                                        }
                                        val value = TasksSnapshot(TaskHelper.sortTasks(parsed), tracks)
                                        _tasksSnapshotFlow.value = value
                                        if (!snapshot.metadata.hasPendingWrites()) {
                                            saveLastKnown(username, listenerUid, value)
                                        }
                                    }
                                }
                            }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    synchronized(lock) {
                        if (observingJob !== thisJob || activeUsername != username) return@launch
                        hadObserverError.set(true)
                        if (FirestoreBackoffTracker.isResourceExhausted(e)) {
                            FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown()
                            scheduleBackoffReconnectLocked(username)
                            _errorFlow.value = FirestoreBackoffTracker.formatBackoffMessage()
                            restoreLastKnownIfMissing(username)
                        } else {
                            _errorFlow.value = TasksErrorFormatter.formatArabicError(e)
                        }
                    }
                }
            }
        }
    }

    fun manualRetry(username: String) {
        FirestoreBackoffTracker.prepareManualRetry()
        _errorFlow.value = null
        startObserving(username, forceManual = true)
    }

    private fun scheduleBackoffReconnectLocked(username: String, waitOverride: Long? = null) {
        if (!FirestoreBackoffTracker.shouldScheduleAutoRetry()) return
        if (backoffRetryJob?.isActive == true) return
        val waitMs = waitOverride ?: FirestoreBackoffTracker.remainingCooldownMs()
            .coerceAtLeast(FirestoreBackoffTracker.COOLDOWN_MS)
        backoffRetryJob = repositoryScope.launch {
            delay(waitMs)
            val thisJob = coroutineContext[Job]
            synchronized(lock) {
                if (backoffRetryJob !== thisJob) return@launch
                backoffRetryJob = null
                if (activeUsername == username && FirestoreBackoffTracker.shouldScheduleAutoRetry()) {
                    startObserving(username)
                }
            }
        }
    }

    // This only inspects the previously authenticated local identity; it makes no new auth request.
    private fun localAccountUid(username: String): String? {
        if (sessionStore.getSavedUsername() != username) return null
        return runCatching { OfficeFirestoreProvider.getFirebaseAuth(appContext).currentUser }
            .getOrNull()
            ?.takeIf { it.email.equals("$username@rhmvo.app", ignoreCase = true) }
            ?.uid
    }

    private fun restoreLastKnownIfMissing(username: String) {
        if (_tasksSnapshotFlow.value != null) return
        val uid = localAccountUid(username) ?: return
        val generation = cacheGeneration
        repositoryScope.launch {
            synchronized(lock) {
                if (generation != cacheGeneration || activeUsername != username ||
                    localAccountUid(username) != uid || _tasksSnapshotFlow.value != null
                ) return@launch
                val cached = lastKnownCache.read(username, uid) ?: return@launch
                _tasksSnapshotFlow.value = cached
            }
        }
    }

    private fun saveLastKnown(username: String, uid: String, snapshot: TasksSnapshot) {
        val generation = ++cacheGeneration
        repositoryScope.launch {
            synchronized(lock) {
                if (generation != cacheGeneration || localAccountUid(username) != uid) return@launch
                runCatching { lastKnownCache.write(username, uid, snapshot) }
            }
        }
    }

    private fun invalidateLastKnown() {
        cacheGeneration++
        lastKnownCache.clear()
        _tasksSnapshotFlow.value = TasksSnapshot(emptyList(), listOf(TaskTrack.defaultTrack()))
    }

    fun stopObserving(clearData: Boolean = true) {
        synchronized(lock) {
            backoffRetryJob?.cancel()
            backoffRetryJob = null
            stopObservingInternalLocked()
            activeUsername = null
            if (clearData) {
                cacheGeneration++
                snapshotUsername = null
                hadObserverError.set(false)
                _tasksSnapshotFlow.value = null
                _errorFlow.value = null
            }
        }
    }

    private fun stopObservingInternalLocked() {
        observingJob?.cancel()
        observingJob = null
        tasksRegistration?.remove()
        tasksRegistration = null
    }

    suspend fun addTask(
        username: String,
        text: String,
        starred: Boolean,
        order: Long,
        trackId: String? = null,
        description: String = "",
        schedule: String = "",
        kind: String = TaskHelper.KIND_TASK,
        unitId: String? = null
    ): Result<Unit> = executeWrite(username) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@executeWrite
        val docRef = firestore.collection(TASKS_COLLECTION).document()
        val data = hashMapOf<String, Any>(
            FIELD_TEXT to trimmed,
            FIELD_DONE to false,
            FIELD_STARRED to starred,
            FIELD_ORDER to order,
            FIELD_CREATED_AT to FieldValue.serverTimestamp()
        )
        // Every task and automation carries the half of the office that owns it, so routing
        // never depends on the task text.
        val resolvedUnitId = OfficeUnitHelper.resolveUnitId(unitId, trackName = null)
        data[OfficeUnitHelper.FIELD_UNIT_ID] = resolvedUnitId
        data[OfficeUnitHelper.FIELD_UNIT_CHANNEL] = OfficeUnitHelper.channelFor(resolvedUnitId)
        val normalizedTrackId = trackId?.trim()?.takeIf { it.isNotEmpty() && it != TaskTrack.DEFAULT_ID }
        if (normalizedTrackId != null) {
            data[FIELD_TRACK_ID] = normalizedTrackId
        }
        // Automation fields are written only for automation tasks, so ordinary tasks keep
        // exactly the document shape they had before.
        if (kind == TaskHelper.KIND_AUTOMATION) {
            data[TaskHelper.FIELD_KIND] = TaskHelper.KIND_AUTOMATION
            val trimmedDescription = description.trim()
            if (trimmedDescription.isNotEmpty()) {
                data[TaskHelper.FIELD_DESCRIPTION] = trimmedDescription
            }
            val trimmedSchedule = schedule.trim()
            if (trimmedSchedule.isNotEmpty()) {
                data[TaskHelper.FIELD_SCHEDULE] = trimmedSchedule
            }
        }
        docRef.set(data).awaitResult()
    }

    suspend fun setTaskDone(
        username: String,
        taskId: String,
        done: Boolean
    ): Result<Unit> = executeWrite(username) {
        firestore.collection(TASKS_COLLECTION)
            .document(taskId)
            .update(FIELD_DONE, done)
            .awaitResult()
    }

    suspend fun setTaskDoneAndArchived(
        username: String,
        task: TaskItem,
        done: Boolean
    ): Result<Unit> = executeWrite(username) {
        val updates = TaskHelper.buildCompletionUpdatePayload(task, done)
        firestore.collection(TASKS_COLLECTION)
            .document(task.id)
            .update(updates)
            .awaitResult()
    }

    suspend fun setTaskStarred(
        username: String,
        taskId: String,
        starred: Boolean
    ): Result<Unit> = executeWrite(username) {
        firestore.collection(TASKS_COLLECTION)
            .document(taskId)
            .update(FIELD_STARRED, starred)
            .awaitResult()
    }

    /**
     * Marks a task (or automation) as requested for execution. The assistant watches this
     * field, executes the task, and writes executionStatus/executionResult back.
     */
    suspend fun requestExecution(
        username: String,
        taskId: String
    ): Result<Unit> = executeWrite(username) {
        val updates = hashMapOf<String, Any>(
            FIELD_EXECUTION_REQUESTED_AT to FieldValue.serverTimestamp(),
            FIELD_EXECUTION_STATUS to EXECUTION_STATUS_PENDING,
            FIELD_EXECUTION_REQUESTED_BY to username
        )
        firestore.collection(TASKS_COLLECTION)
            .document(taskId)
            .set(updates, SetOptions.merge())
            .awaitResult()
    }

    suspend fun updateTaskText(
        username: String,
        taskId: String,
        newText: String
    ): Result<Unit> = executeWrite(username) {
        val trimmed = newText.trim()
        if (trimmed.isEmpty()) return@executeWrite
        firestore.collection(TASKS_COLLECTION)
            .document(taskId)
            .update(FIELD_TEXT, trimmed)
            .awaitResult()
    }

    suspend fun deleteTask(
        username: String,
        taskId: String
    ): Result<Unit> = executeWrite(username) {
        firestore.collection(TASKS_COLLECTION)
            .document(taskId)
            .delete()
            .awaitResult()
    }

    suspend fun setTaskArchived(
        username: String,
        task: TaskItem,
        archived: Boolean
    ): Result<Unit> = executeWrite(username) {
        val updates = TaskHelper.buildArchiveUpdatePayload(task, archived)
        firestore.collection(TASKS_COLLECTION)
            .document(task.id)
            .update(updates)
            .awaitResult()
    }

    suspend fun archiveTasks(
        username: String,
        tasks: List<TaskItem>
    ): Result<Unit> = executeWrite(username) {
        if (tasks.isEmpty()) return@executeWrite
        val collection = firestore.collection(TASKS_COLLECTION)
        for (chunk in tasks.chunked(450)) {
            val batch = firestore.batch()
            for (task in chunk) {
                val updates = TaskHelper.buildArchiveUpdatePayload(task, archived = true)
                batch.update(collection.document(task.id), updates)
            }
            batch.commit().awaitResult()
        }
    }

    suspend fun reorderTasks(
        username: String,
        orderUpdates: List<Pair<String, Long>>
    ): Result<Unit> = executeWrite(username) {
        if (orderUpdates.isEmpty()) return@executeWrite
        val batch = firestore.batch()
        val collection = firestore.collection(TASKS_COLLECTION)
        for ((taskId, newOrder) in orderUpdates) {
            batch.update(collection.document(taskId), FIELD_ORDER, newOrder)
        }
        batch.commit().awaitResult()
    }

    suspend fun saveTracks(
        username: String,
        tracks: List<TaskTrack>
    ): Result<Unit> = executeWrite(username) {
        val normalized = TaskTrackHelper.normalizeSequentialOrders(
            TaskTrackHelper.ensureDefaultAndSort(tracks)
        )
        firestore.collection(TASKS_COLLECTION)
            .document(TRACKS_DOC_ID)
            .set(buildTracksDocumentMap(normalized))
            .awaitResult()
    }

    suspend fun deleteTrackAndResetTasks(
        username: String,
        updatedTracks: List<TaskTrack>,
        affectedTaskIds: List<String>
    ): Result<Unit> = executeWrite(username) {
        val normalized = TaskTrackHelper.normalizeSequentialOrders(
            TaskTrackHelper.ensureDefaultAndSort(updatedTracks)
        )
        val collection = firestore.collection(TASKS_COLLECTION)
        val batch = firestore.batch()
        batch.set(collection.document(TRACKS_DOC_ID), buildTracksDocumentMap(normalized))
        for (taskId in affectedTaskIds) {
            batch.update(collection.document(taskId), FIELD_TRACK_ID, FieldValue.delete())
        }
        batch.commit().awaitResult()
    }

    private suspend fun executeWrite(
        username: String,
        block: suspend () -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (FirestoreBackoffTracker.isQuotaCoolingDown()) {
            return@withContext Result.failure(
                TasksOperationException(FirestoreBackoffTracker.formatBackoffMessage())
            )
        }
        try {
            OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (FirestoreBackoffTracker.isResourceExhausted(e)) {
                FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown()
            }
            Result.failure(TasksOperationException(TasksErrorFormatter.formatArabicError(e), e))
        }
    }

    private fun parseTaskDocument(doc: DocumentSnapshot): TaskItem? {
        if (doc.id == TRACKS_DOC_ID || doc.id == AI_STATE_DOC_ID) return null
        val rawData = doc.data ?: return null
        val createdAtMillis = doc.getTimestamp(
            FIELD_CREATED_AT,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        )?.toDate()?.time ?: 0L
        return TaskHelper.parseFromMap(
            id = doc.id,
            data = rawData,
            createdAtMillis = createdAtMillis
        )
    }

    private fun parseTracksDocument(doc: DocumentSnapshot?): List<TaskTrack> {
        if (doc == null || !doc.exists()) {
            return listOf(TaskTrack.defaultTrack())
        }
        val rawItems = doc.get(FIELD_TRACKS) as? List<*> ?: return listOf(TaskTrack.defaultTrack())
        val parsed = rawItems.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (map[FIELD_TRACK_ITEM_ID] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val name = (map[FIELD_TRACK_ITEM_NAME] as? String)?.trim()?.takeIf { it.isNotEmpty() }
                ?: if (id == TaskTrack.DEFAULT_ID) TaskTrack.DEFAULT_NAME else return@mapNotNull null
            val order = (map[FIELD_TRACK_ITEM_ORDER] as? Number)?.toLong() ?: 0L
            val pinned = map[FIELD_TRACK_ITEM_PINNED] as? Boolean ?: false
            TaskTrack(
                id = id,
                name = name,
                order = order,
                pinned = pinned
            )
        }
        return TaskTrackHelper.ensureDefaultAndSort(parsed)
    }

    private fun buildTracksDocumentMap(tracks: List<TaskTrack>): HashMap<String, Any> {
        val items = tracks.map { track ->
            hashMapOf<String, Any>(
                FIELD_TRACK_ITEM_ID to track.id,
                FIELD_TRACK_ITEM_NAME to track.name,
                FIELD_TRACK_ITEM_ORDER to track.order,
                FIELD_TRACK_ITEM_PINNED to track.pinned
            )
        }
        // Intentionally NO "text" field so task parsers skip this document
        return hashMapOf(FIELD_TRACKS to items)
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exception ->
            if (cont.isActive) cont.resumeWithException(exception)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }

    companion object {
        private const val TASKS_PREFS_NAME = "rhmvo_tasks_prefs"
        private const val KEY_TASKS_SEEDED = "tasks_seeded_v1"
        // Minimum gap between tasks-listener attaches. Each attach costs one read per task doc.
        private const val ATTACH_GUARD_MS = 45_000L

        @Volatile
        private var lastAttachAtMs = 0L

        const val TASKS_COLLECTION = "tasks"
        const val FIELD_EXECUTION_REQUESTED_AT = "executionRequestedAt"
        const val FIELD_EXECUTION_STATUS = "executionStatus"
        const val FIELD_EXECUTION_REQUESTED_BY = "executionRequestedBy"
        const val EXECUTION_STATUS_PENDING = "pending"
        const val TRACKS_DOC_ID = "_tracks"
        const val AI_STATE_DOC_ID = "ai_state"
        const val FIELD_AI_ENABLED = "enabled"
        const val FIELD_UPDATED_AT = "updatedAt"
        const val FIELD_UPDATED_BY = "updatedBy"
        const val FIELD_TEXT = "text"
        const val FIELD_DONE = "done"
        const val FIELD_STARRED = "starred"
        const val FIELD_ORDER = "order"
        const val FIELD_CREATED_AT = "createdAt"
        const val FIELD_TRACK_ID = "trackId"
        const val FIELD_ARCHIVED = TaskHelper.FIELD_ARCHIVED

        const val FIELD_TRACKS = "tracks"
        const val FIELD_TRACK_ITEM_ID = "id"
        const val FIELD_TRACK_ITEM_NAME = "name"
        const val FIELD_TRACK_ITEM_ORDER = "order"
        const val FIELD_TRACK_ITEM_PINNED = "pinned"

        @Volatile
        private var instance: TasksRepository? = null

        fun getInstance(context: Context): TasksRepository {
            return instance ?: synchronized(this) {
                instance ?: TasksRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}



