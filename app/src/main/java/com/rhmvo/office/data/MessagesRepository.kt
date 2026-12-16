package com.rhmvo.office.data

import android.content.Context
import android.util.Base64
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.Timestamp
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.notifications.AppVisibilityTracker
import com.rhmvo.office.notifications.NotificationHelper
import com.rhmvo.office.util.MentionParser
import com.rhmvo.office.util.TimestampUtils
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
import java.util.Date
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.coroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MessagesRepository private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    // Exactly ONE listener for the messages collection per process
    private var messagesRegistration: ListenerRegistration? = null
    private var observingJob: Job? = null
    private var backoffRetryJob: Job? = null
    @Volatile
    private var activeUsername: String? = null
    private var initialSnapshotDelivered = false
    private val knownMessageIds = HashSet<String>()

    // Older pages fetched on demand when he scrolls to the top. The live listener keeps
    // replacing only the newest window; everything older is merged on top of it.
    @Volatile
    private var hasOlderPages = false
    @Volatile
    private var noMoreOlderPages = false
    @Volatile
    private var isLoadingOlderPage = false
    private var oldestLoadedDoc: DocumentSnapshot? = null

    private val _messagesFlow = MutableStateFlow<List<ChatMessage>?>(null)
    val messagesFlow: StateFlow<List<ChatMessage>?> = _messagesFlow.asStateFlow()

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
            if (messagesRegistration != null || observingJob?.isActive == true) {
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

    /**
     * Attaches exactly ONE snapshot listener for the process lifetime.
     * Subsequent calls, tab switches, or service restarts will NOT re-attach or re-query.
     */
    fun startObserving(username: String, forceManual: Boolean = false) {
        synchronized(lock) {
            if (activeUsername == username && (messagesRegistration != null || observingJob?.isActive == true)) {
                // Exactly ONE listener per process — do not recreate
                return
            }

            // Attach guard: rapid tab switches and preview reloads must not re-pay the
            // initial snapshot cost (MESSAGES_LIMIT reads) within the same minute.
            if (!forceManual &&
                System.currentTimeMillis() - lastAttachAtMs < ATTACH_GUARD_MS
            ) {
                activeUsername = username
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
            initialSnapshotDelivered = false
            knownMessageIds.clear()

            lastAttachAtMs = System.currentTimeMillis()
            // Catch-up: when messages are already held, re-attaching asks only for documents
            // newer than the newest one in memory instead of re-reading the whole window.
            val catchUpNewestMillis = _messagesFlow.value.orEmpty()
                .filter { it.roomId.isBlank() || it.roomId == OfficeDirectory.GROUP_ROOM_ID }
                .maxOfOrNull { it.createdAtMillis }
                ?.takeIf { it > 0L }
            observingJob = scope.launch {
                val thisJob = coroutineContext[Job]
                try {
                    OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
                    val firestore = OfficeFirestoreProvider.getFirestore(appContext)

                    // Messages query orderBy(timestamp desc).limit(50)
                    // In this Firestore database schema and security rules, the message timestamp
                    // is stored in `createdAt`.
                    val query = if (catchUpNewestMillis != null) {
                        firestore.collection(MESSAGES_COLLECTION)
                            .whereGreaterThan(FIELD_TIMESTAMP, Timestamp(Date(catchUpNewestMillis)))
                            .orderBy(FIELD_TIMESTAMP, Query.Direction.ASCENDING)
                            .limit(MESSAGES_LIMIT)
                    } else {
                        firestore.collection(MESSAGES_COLLECTION)
                            .orderBy(FIELD_TIMESTAMP, Query.Direction.DESCENDING)
                            .limit(MESSAGES_LIMIT)
                    }

                    synchronized(lock) {
                        if (observingJob !== thisJob ||
                            activeUsername != username ||
                            messagesRegistration != null
                        ) {
                            return@launch
                        }
                        messagesRegistration = query.addSnapshotListener { snapshot, error ->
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
                                    _errorFlow.value = "تعذر تحديث الرسائل، تحقق من الاتصال."
                                }
                                // Preserve last successful _messagesFlow value
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val isFromCache = snapshot.metadata.isFromCache
                                if (!isFromCache) {
                                    FirestoreBackoffTracker.recordSuccess()
                                    _errorFlow.value = null
                                }
                                val parsed = snapshot.documents.mapNotNull { doc ->
                                    parseMessageDocument(doc)
                                }
                                    .filter { it.roomId.isBlank() || it.roomId == OfficeDirectory.GROUP_ROOM_ID }
                                    .sortedWith(compareBy<ChatMessage> { it.createdAtMillis }.thenBy { it.id })

                                notifyNewExternalMessagesIfNeeded(username, parsed)

                                synchronized(lock) {
                                    if (hasOlderPages || catchUpNewestMillis != null) {
                                        _messagesFlow.value = mergeWithPrevious(parsed)
                                    } else {
                                        // Hold the cursor on the oldest message of the live window
                                        // until the first older page is requested.
                                        oldestLoadedDoc = snapshot.documents.lastOrNull()
                                        _messagesFlow.value = parsed
                                    }
                                }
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
                        _errorFlow.value = "تعذر الاتصال بقاعدة بيانات الرسائل."
                    }
                }
            }
        }
    }

    private fun mergeWithPrevious(newest: List<ChatMessage>): List<ChatMessage> {
        val byId = LinkedHashMap<String, ChatMessage>()
        newest.forEach { byId[it.id] = it }
        _messagesFlow.value.orEmpty().forEach { byId.putIfAbsent(it.id, it) }
        return byId.values.sortedWith(
            compareBy<ChatMessage> { it.createdAtMillis }.thenBy { it.id }
        )
    }

    private suspend fun <T> Task<T>.awaitResult(): T =
        suspendCancellableCoroutine { continuation ->
            addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    continuation.resume(task.result)
                } else {
                    continuation.resumeWithException(
                        task.exception ?: IllegalStateException("Firestore task failed")
                    )
                }
            }
        }

    /**
     * Loads one older page (MESSAGES_LIMIT messages) before the oldest message we hold.
     * Only called when he scrolls to the top, never by the live listener.
     * Returns how many messages were added; 0 means there is nothing older.
     */
    suspend fun loadOlderPage(username: String): Int {
        val anchor: DocumentSnapshot = synchronized(lock) {
            if (isLoadingOlderPage || noMoreOlderPages) return 0
            val oldest = oldestLoadedDoc ?: return 0
            isLoadingOlderPage = true
            oldest
        }
        return try {
            OfficeFirestoreProvider.ensureAuthenticated(appContext, username)
            val firestore = OfficeFirestoreProvider.getFirestore(appContext)
            val snapshot = firestore.collection(MESSAGES_COLLECTION)
                .orderBy(FIELD_TIMESTAMP, Query.Direction.DESCENDING)
                .startAfter(anchor)
                .limit(MESSAGES_LIMIT)
                .get()
                .awaitResult()

            val parsed = snapshot.documents.mapNotNull { doc -> parseMessageDocument(doc) }
                .filter { it.roomId.isBlank() || it.roomId == OfficeDirectory.GROUP_ROOM_ID }

            synchronized(lock) {
                if (parsed.isEmpty()) {
                    noMoreOlderPages = true
                } else {
                    snapshot.documents.lastOrNull()?.let { oldestLoadedDoc = it }
                    hasOlderPages = true
                    val byId = LinkedHashMap<String, ChatMessage>()
                    _messagesFlow.value.orEmpty().forEach { byId[it.id] = it }
                    parsed.forEach { byId[it.id] = it }
                    _messagesFlow.value = byId.values.sortedWith(
                        compareBy<ChatMessage> { it.createdAtMillis }.thenBy { it.id }
                    )
                }
                isLoadingOlderPage = false
            }
            parsed.size
        } catch (e: CancellationException) {
            synchronized(lock) { isLoadingOlderPage = false }
            throw e
        } catch (e: Throwable) {
            synchronized(lock) { isLoadingOlderPage = false }
            0
        }
    }

    fun manualRetry(username: String) {
        FirestoreBackoffTracker.prepareManualRetry()
        _errorFlow.value = null
        startObserving(username, forceManual = true)
    }

    private fun notifyNewExternalMessagesIfNeeded(
        username: String,
        parsed: List<ChatMessage>
    ) {
        val shouldNotify = synchronized(lock) {
            if (!initialSnapshotDelivered) {
                knownMessageIds.clear()
                parsed.forEach { knownMessageIds.add(it.id) }
                initialSnapshotDelivered = true
                return@synchronized emptyList()
            }
            val newlyAdded = parsed.filter { msg ->
                knownMessageIds.add(msg.id) && msg.sender != username
            }
            newlyAdded
        }

        if (shouldNotify.isEmpty()) return
        val sessionStore = SessionStore(appContext)
        if (!sessionStore.isNotificationsServiceEnabled() || AppVisibilityTracker.isChatForeground) {
            return
        }
        for (msg in shouldNotify) {
            runCatching {
                NotificationHelper.showGroupMessageNotification(
                    context = appContext,
                    message = msg,
                    isMention = MentionParser.isUserMentioned(msg, username)
                )
            }
        }
    }

    private fun scheduleBackoffReconnectLocked(username: String) {
        if (!FirestoreBackoffTracker.shouldScheduleAutoRetry()) return
        if (backoffRetryJob?.isActive == true) return
        val waitMs = FirestoreBackoffTracker.remainingCooldownMs()
            .coerceAtLeast(FirestoreBackoffTracker.COOLDOWN_MS)
        backoffRetryJob = scope.launch {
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

    fun restartIfDisconnected(username: String) {
        if (FirestoreBackoffTracker.isQuotaCoolingDown() || FirestoreBackoffTracker.isAutoRetryPaused()) {
            _errorFlow.value = FirestoreBackoffTracker.formatBackoffMessage()
            return
        }
        val needsStart = synchronized(lock) {
            messagesRegistration == null && observingJob?.isActive != true
        }
        if (needsStart) {
            startObserving(username)
        }
    }

    fun stopObserving() {
        synchronized(lock) {
            backoffRetryJob?.cancel()
            backoffRetryJob = null
            stopObservingInternalLocked()
            activeUsername = null
            initialSnapshotDelivered = false
            knownMessageIds.clear()
            hasOlderPages = false
            noMoreOlderPages = false
            isLoadingOlderPage = false
            oldestLoadedDoc = null
            _messagesFlow.value = null
            _errorFlow.value = null
        }
    }

    private fun stopObservingInternalLocked() {
        observingJob?.cancel()
        observingJob = null
        messagesRegistration?.remove()
        messagesRegistration = null
    }

    fun parseMessageDocument(doc: DocumentSnapshot): ChatMessage? {
        val docId = doc.id
        val roomId = doc.getString("roomId").orEmpty()
        val sender = doc.getString("sender").orEmpty()
        val text = doc.getString("text").orEmpty()
        val imageBase64 = extractImagePayload(doc)
        val audioBase64 = doc.getString("audioBase64")?.trim()?.takeIf { it.isNotEmpty() }
            ?: doc.getBlob("audioBase64")?.toBytes()?.let { bytes ->
                Base64.encodeToString(bytes, Base64.NO_WRAP)
            }?.takeIf { it.isNotBlank() }
        val hasImage = doc.getBoolean("hasImage") ?: (imageBase64 != null)
        val hasAudio = doc.getBoolean("hasAudio") ?: (audioBase64 != null)

        if (text.isBlank() && imageBase64 == null && audioBase64 == null && sender.isBlank() && !hasImage && !hasAudio) {
            return null
        }

        val mentions: List<String> = when (val m = doc.get("mentions")) {
            is List<*> -> m.mapNotNull { it as? String }
            else -> emptyList()
        }

        val replyToId = doc.getString("replyToId")?.takeIf { it.isNotBlank() }
        val replyToSender = doc.getString("replyToSender")?.takeIf { it.isNotBlank() }
        val replyToPreview = doc.getString("replyToPreview")?.takeIf { it.isNotBlank() }

        val reactions: Map<String, String> = when (val r = doc.get("reactions")) {
            is Map<*, *> -> r.entries.mapNotNull { (k, v) ->
                val key = k as? String ?: return@mapNotNull null
                val value = v as? String ?: return@mapNotNull null
                key to value
            }.toMap()
            else -> emptyMap()
        }

        val audioDurationSec = (doc.get("audioDurationSec") as? Number)?.toInt()

        val createdAtTs = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: doc.getTimestamp("timestamp", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val createdAtMillis = createdAtTs?.toDate()?.time ?: 0L
        val createdAtIso = if (createdAtMillis > 0L) {
            TimestampUtils.formatMillisToIso(createdAtMillis)
        } else {
            ""
        }

        val updatedAtTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: createdAtTs
        val updatedAtMillis = updatedAtTs?.toDate()?.time ?: createdAtMillis
        val updatedAtIso = if (updatedAtMillis > 0L) {
            TimestampUtils.formatMillisToIso(updatedAtMillis)
        } else {
            createdAtIso
        }

        val mode = ChatMessageMode.normalize(runCatching { doc.getString("mode") }.getOrNull())
        val track = doc.getString("track")?.takeIf { it.isNotBlank() }

        return ChatMessage(
            id = docId,
            roomId = roomId,
            sender = sender,
            text = text,
            mentions = mentions,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToPreview = replyToPreview,
            reactions = reactions,
            hasImage = hasImage,
            hasAudio = hasAudio,
            imageBase64 = imageBase64,
            audioBase64 = audioBase64,
            audioDurationSec = audioDurationSec,
            createdAtIso = createdAtIso,
            createdAtMillis = createdAtMillis,
            updatedAtIso = updatedAtIso,
            updatedAtMillis = updatedAtMillis,
            mode = mode,
            track = track
        )
    }

    private fun extractImagePayload(doc: DocumentSnapshot): String? {
        val candidateKeys = listOf("imageBase64", "imageUrl", "image", "photoBase64", "mediaUrl", "attachmentUrl")
        for (key in candidateKeys) {
            val strVal = runCatching { doc.getString(key) }.getOrNull()?.trim()
            if (!strVal.isNullOrEmpty()) return strVal

            val blobVal = runCatching { doc.getBlob(key) }.getOrNull()?.toBytes()
            if (blobVal != null && blobVal.isNotEmpty()) {
                return Base64.encodeToString(blobVal, Base64.NO_WRAP)
            }

            val mapVal = runCatching { doc.get(key) as? Map<*, *> }.getOrNull()
            if (mapVal != null) {
                val nested = (mapVal["base64"] as? String)
                    ?: (mapVal["url"] as? String)
                    ?: (mapVal["uri"] as? String)
                if (!nested.isNullOrBlank()) return nested.trim()
            }
        }
        return null
    }

    companion object {
        const val MESSAGES_COLLECTION = "messages"
        // In this project's Firestore database schema and security rules, the timestamp field is `createdAt`.
        const val FIELD_TIMESTAMP = "createdAt"
        const val MESSAGES_LIMIT = 30L
        // Minimum gap between message-listener attaches. Each attach costs MESSAGES_LIMIT reads.
        private const val ATTACH_GUARD_MS = 45_000L

        @Volatile
        private var lastAttachAtMs = 0L

        @Volatile
        private var instance: MessagesRepository? = null

        fun getInstance(context: Context): MessagesRepository {
            return instance ?: synchronized(this) {
                instance ?: MessagesRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}


/** Blue read tick support: one last-read document per member in the "reads" collection. */
object ChatReadState {
    const val ABOL3ZM_USERNAME = "abol3zm"
    val abol3zmSeenAtMs = kotlinx.coroutines.flow.MutableStateFlow(0L)
}

object ReadReceiptsRepository {
    const val READS_COLLECTION = "reads"
    private const val FIELD_LAST_READ_MS = "lastReadAtMs"
    private var registration: com.google.firebase.firestore.ListenerRegistration? = null

    fun startObserving(firestore: com.google.firebase.firestore.FirebaseFirestore) {
        if (registration != null) return
        registration = firestore.collection(READS_COLLECTION)
            .document(ChatReadState.ABOL3ZM_USERNAME)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                // Single-document read: 1 read per change instead of one read per member doc.
                val seen = snapshot.getLong(FIELD_LAST_READ_MS) ?: 0L
                ChatReadState.abol3zmSeenAtMs.value = seen
            }
    }

    fun stopObserving() {
        registration?.remove()
        registration = null
    }

    fun markRead(
        firestore: com.google.firebase.firestore.FirebaseFirestore,
        username: String,
        atMillis: Long
    ) {
        runCatching {
            firestore.collection(READS_COLLECTION)
                .document(username)
                .set(
                    mapOf<String, Any>(
                        "username" to username,
                        FIELD_LAST_READ_MS to atMillis
                    )
                )
        }
    }
}

