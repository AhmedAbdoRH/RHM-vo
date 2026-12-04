package com.rhmvo.office.data

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.rhmvo.office.model.AutomationHelper
import com.rhmvo.office.model.AutomationItem
import com.rhmvo.office.model.OfficeDirectory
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
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AutomationsOperationException(
    override val message: String,
    cause: Throwable? = null
) : Exception(message, cause)

object AutomationsErrorFormatter {
    fun formatArabicError(err: Throwable): String {
        if (err is AutomationsOperationException) {
            return err.message
        }
        if (FirestoreBackoffTracker.isResourceExhausted(err) || FirestoreBackoffTracker.isQuotaCoolingDown()) {
            return FirestoreBackoffTracker.formatBackoffMessage()
        }
        val firestoreEx = findFirestoreException(err)
        if (firestoreEx != null) {
            return when (firestoreEx.code) {
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                    FirestoreBackoffTracker.formatBackoffMessage()
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "ليس لديك صلاحية تعديل أو عرض الأتمتة."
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
                        "تعذر تحديث الأتمتة، تحقق من الاتصال وحاول مرة أخرى."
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
        if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
            return "ليس لديك صلاحية تعديل أو عرض الأتمتة."
        }
        return "تعذر تحديث حالة الأتمتة، تحقق من الاتصال وحاول مرة أخرى."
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

class AutomationsRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private val firestore: FirebaseFirestore by lazy {
        OfficeFirestoreProvider.getFirestore(appContext)
    }

    // At most ONE listener for the automations collection, attached ONLY while Automation tab is visible
    private var automationsRegistration: ListenerRegistration? = null
    private var observingJob: Job? = null
    private var backoffRetryJob: Job? = null
    @Volatile
    private var activeUsername: String? = null

    private val _automationsFlow = MutableStateFlow<List<AutomationItem>?>(null)
    val automationsFlow: StateFlow<List<AutomationItem>?> = _automationsFlow.asStateFlow()

    private val _errorFlow = MutableStateFlow<String?>(null)
    val errorFlow: StateFlow<String?> = _errorFlow.asStateFlow()

    init {
        FirestoreBackoffTracker.addForegroundListener {
            onAppForeground()
        }
    }

    private fun onAppForeground() {
        val usernameToResume = synchronized(lock) {
            val username = activeUsername ?: return
            if (automationsRegistration != null || observingJob?.isActive == true) {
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

    fun startObserving(username: String, forceManual: Boolean = false) {
        synchronized(lock) {
            if (activeUsername == username && (automationsRegistration != null || observingJob?.isActive == true)) {
                return
            }
            if (!forceManual &&
                (FirestoreBackoffTracker.isQuotaCoolingDown() || FirestoreBackoffTracker.isAutoRetryPaused())
            ) {
                activeUsername = username
                _errorFlow.value = FirestoreBackoffTracker.formatBackoffMessage()
                if (FirestoreBackoffTracker.shouldScheduleAutoRetry()) {
                    scheduleBackoffReconnectLocked(username)
                }
                return
            }
            backoffRetryJob?.cancel()
            backoffRetryJob = null
            stopObservingInternalLocked()
            activeUsername = username

            observingJob = repositoryScope.launch {
                val thisJob = coroutineContext[Job]
                try {
                    OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
                    synchronized(lock) {
                        if (observingJob !== thisJob ||
                            activeUsername != username ||
                            automationsRegistration != null
                        ) {
                            return@launch
                        }
                        automationsRegistration = firestore
                            .collection(AutomationHelper.COLLECTION_AUTOMATIONS)
                            .addSnapshotListener { snapshot, error ->
                                if (error != null) {
                                    val isQuota = FirestoreBackoffTracker.isResourceExhausted(error)
                                    if (isQuota) {
                                        FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown()
                                        synchronized(lock) {
                                            stopObservingInternalLocked()
                                            if (activeUsername == username &&
                                                FirestoreBackoffTracker.shouldScheduleAutoRetry()
                                            ) {
                                                scheduleBackoffReconnectLocked(username)
                                            }
                                        }
                                        _errorFlow.value = FirestoreBackoffTracker.formatBackoffMessage()
                                    } else {
                                        _errorFlow.value = AutomationsErrorFormatter.formatArabicError(error)
                                    }
                                    // Preserve last successful _automationsFlow value
                                    return@addSnapshotListener
                                }
                                if (snapshot != null) {
                                    if (!snapshot.metadata.isFromCache) {
                                        FirestoreBackoffTracker.recordSuccess()
                                        _errorFlow.value = null
                                    }
                                    val parsed = snapshot.documents.mapNotNull { doc ->
                                        parseAutomationDocument(doc)
                                    }
                                    _automationsFlow.value = AutomationHelper.sortAutomations(parsed)
                                }
                            }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    if (FirestoreBackoffTracker.isResourceExhausted(e)) {
                        FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown()
                        synchronized(lock) {
                            if (activeUsername == username &&
                                FirestoreBackoffTracker.shouldScheduleAutoRetry()
                            ) {
                                scheduleBackoffReconnectLocked(username)
                            }
                        }
                        _errorFlow.value = FirestoreBackoffTracker.formatBackoffMessage()
                    } else {
                        _errorFlow.value = AutomationsErrorFormatter.formatArabicError(e)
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

    private fun scheduleBackoffReconnectLocked(username: String) {
        if (!FirestoreBackoffTracker.shouldScheduleAutoRetry()) return
        if (backoffRetryJob?.isActive == true) return
        val waitMs = FirestoreBackoffTracker.remainingCooldownMs()
            .coerceAtLeast(FirestoreBackoffTracker.COOLDOWN_MS)
        backoffRetryJob = repositoryScope.launch {
            delay(waitMs)
            val stillActive = synchronized(lock) { activeUsername == username }
            if (stillActive &&
                FirestoreBackoffTracker.shouldScheduleAutoRetry() &&
                !FirestoreBackoffTracker.isQuotaCoolingDown()
            ) {
                startObserving(username)
            }
        }
    }

    fun stopObserving(clearData: Boolean = false) {
        synchronized(lock) {
            backoffRetryJob?.cancel()
            backoffRetryJob = null
            stopObservingInternalLocked()
            activeUsername = null
            if (clearData) {
                _automationsFlow.value = null
                _errorFlow.value = null
            }
        }
    }

    private fun stopObservingInternalLocked() {
        observingJob?.cancel()
        observingJob = null
        automationsRegistration?.remove()
        automationsRegistration = null
    }

    /**
     * Only write path in AutomationsRepository:
     * updates ONLY `enabled`, `status` ("paused" or "active"), and `updatedAt` on the target doc.
     */
    suspend fun setAutomationEnabled(
        username: String,
        automationId: String,
        enabled: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!OfficeDirectory.canControlAutomations(username)) {
            return@withContext Result.failure(
                AutomationsOperationException("ليس لديك صلاحية تعديل حالة الأتمتة.")
            )
        }
        if (automationId.isBlank()) {
            return@withContext Result.failure(
                AutomationsOperationException("معرف الأتمتة غير صالح.")
            )
        }
        if (FirestoreBackoffTracker.isQuotaCoolingDown()) {
            return@withContext Result.failure(
                AutomationsOperationException(FirestoreBackoffTracker.formatBackoffMessage())
            )
        }
        try {
            OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
            val updates = AutomationHelper.buildToggleUpdatePayload(
                nextEnabled = enabled,
                updatedAtValue = FieldValue.serverTimestamp()
            )
            firestore.collection(AutomationHelper.COLLECTION_AUTOMATIONS)
                .document(automationId)
                .update(updates)
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (FirestoreBackoffTracker.isResourceExhausted(e)) {
                FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown()
            }
            Result.failure(
                AutomationsOperationException(AutomationsErrorFormatter.formatArabicError(e), e)
            )
        }
    }

    private fun parseAutomationDocument(doc: DocumentSnapshot): AutomationItem? {
        val rawData = doc.data ?: return null
        val enriched = HashMap<String, Any?>(rawData)
        listOf(
            AutomationHelper.FIELD_LAST_RUN_AT,
            AutomationHelper.FIELD_NEXT_RUN_AT,
            AutomationHelper.FIELD_UPDATED_AT
        ).forEach { field ->
            val estimated = runCatching {
                doc.getTimestamp(field, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.getOrNull()
            if (estimated != null) {
                enriched[field] = estimated
            }
        }
        return AutomationHelper.parseFromMap(
            id = doc.id,
            data = enriched,
            timestampExtractor = ::extractFirestoreTimestampMillis
        )
    }

    private fun extractFirestoreTimestampMillis(raw: Any?): Long? {
        return when (raw) {
            is Timestamp -> raw.toDate().time
            else -> AutomationHelper.defaultTimestampMillisExtractor(raw)
        }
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
        @Volatile
        private var instance: AutomationsRepository? = null

        fun getInstance(context: Context): AutomationsRepository {
            return instance ?: synchronized(this) {
                instance ?: AutomationsRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
