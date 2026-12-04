package com.rhmvo.office.data

import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.UserProfile
import com.rhmvo.office.util.ChatInteractionHelper
import com.rhmvo.office.util.ChatSyncHelper
import com.rhmvo.office.util.MediaLimits
import com.rhmvo.office.util.TimestampUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

enum class NetworkErrorKind {
    NONE,
    UNKNOWN_HOST,
    TIMEOUT,
    CONNECTIVITY
}

class FirebaseRestException(
    val statusCode: Int,
    override val message: String,
    val networkKind: NetworkErrorKind = if (statusCode <= 0) NetworkErrorKind.CONNECTIVITY else NetworkErrorKind.NONE
) : Exception(message)

class PayloadTooLargeException(
    override val message: String = "Document exceeds Firestore 1 MiB limit"
) : Exception(message)

object RestErrorFormatter {
    fun arabicReasonForStatus(statusCode: Int): String = when (statusCode) {
        400 -> "طلب غير صالح (Bad Request)"
        401 -> "انتهت صلاحية الجلسة أو التوكن غير صالح (Unauthorized)"
        403 -> "رفض الصلاحية أو قواعد الأمان (Permission Denied)"
        404 -> "المستند غير موجود (Not Found)"
        409 -> "تعارض في المستند (Conflict)"
        413 -> "حجم البيانات كبير جداً (Payload Too Large)"
        429 -> "تم تجاوز حد الطلبات المسموح (Quota Exceeded)"
        in 500..599 -> "خطأ في خادم قاعدة البيانات (Server Error)"
        else -> "رفض الطلب من الخادم"
    }

    private fun unwrapRestCause(err: Throwable): Throwable {
        var current: Throwable? = err
        var depth = 0
        while (current != null && depth < 4) {
            if (current is PayloadTooLargeException || current is FirebaseRestException) {
                return current
            }
            current = current.cause
            depth++
        }
        return err
    }

    fun formatArabicRestError(err: Throwable, operationPrefix: String): String {
        val target = unwrapRestCause(err)
        if (target is PayloadTooLargeException) {
            return "حجم الرسالة يتجاوز الحد الأقصى المسموح به في قاعدة البيانات (1 ميجابايت)."
        }
        if (target is FirebaseRestException) {
            return when (target.networkKind) {
                NetworkErrorKind.UNKNOWN_HOST ->
                    "$operationPrefix: تعذر الوصول إلى الخادم (تعذر حل اسم النطاق، تحقق من الإنترنت)."
                NetworkErrorKind.TIMEOUT ->
                    "$operationPrefix: انتهت مهلة الاتصال بالخادم (Timeout)؛ قد يكون الملف كبيراً أو الشبكة بطيئة."
                NetworkErrorKind.CONNECTIVITY ->
                    "$operationPrefix: لا يوجد اتصال بالإنترنت أو انقطعت الشبكة."
                NetworkErrorKind.NONE -> {
                    val code = target.statusCode
                    if (code <= 0) {
                        "$operationPrefix: تعذر الاتصال بالشبكة."
                    } else {
                        val arabicReason = arabicReasonForStatus(code)
                        val detail = target.message.trim()
                        if (detail.isNotEmpty() && !detail.equals("Commit failed", ignoreCase = true) &&
                            !detail.equals("Query failed", ignoreCase = true) &&
                            !detail.equals("Reaction patch failed", ignoreCase = true)
                        ) {
                            "$operationPrefix — خطأ HTTP $code: $arabicReason ($detail)"
                        } else {
                            "$operationPrefix — خطأ HTTP $code: $arabicReason"
                        }
                    }
                }
            }
        }
        val detail = target.message?.trim().orEmpty()
        return if (detail.isNotEmpty()) {
            "$operationPrefix: $detail"
        } else {
            "$operationPrefix: تحقق من اتصال الإنترنت وحاول مرة أخرى."
        }
    }
}

class FirebaseRestClient(
    private val sessionStore: SessionStore,
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    private val tokenMutex = Mutex()
    @Volatile
    private var useUnorderedQueryFallback = false

    suspend fun signInWithUsername(username: String): AuthTokens = withContext(Dispatchers.IO) {
        tokenMutex.withLock {
            val tokens = performSignInOrSignUp(username)
            sessionStore.saveSession(username, tokens)
            tokens
        }
    }

    suspend fun fetchMessages(roomId: String, username: String): List<ChatMessage> =
        executeWithAuthRetry(username) { idToken ->
            fetchMessagesInternal(roomId, idToken)
        }

    suspend fun fetchNewGroupMessagesSince(
        roomId: String,
        username: String,
        lastSeenCreatedAtIso: String?,
        lastSeenCreatedAtMillis: Long,
        lastSeenMessageId: String?
    ): List<ChatMessage> = executeWithAuthRetry(username) { idToken ->
        fetchNewGroupMessagesInternal(
            roomId = roomId,
            lastSeenCreatedAtIso = lastSeenCreatedAtIso,
            lastSeenCreatedAtMillis = lastSeenCreatedAtMillis,
            lastSeenMessageId = lastSeenMessageId,
            idToken = idToken
        )
    }

    suspend fun fetchBootstrapMessages(
        roomId: String,
        username: String
    ): List<ChatMessage> = executeWithAuthRetry(username) { idToken ->
        fetchBootstrapMessagesInternal(roomId, idToken)
    }

    suspend fun fetchIncrementalMessages(
        roomId: String,
        username: String,
        cursorIso: String
    ): List<ChatMessage> = executeWithAuthRetry(username) { idToken ->
        fetchIncrementalMessagesInternal(roomId, cursorIso, idToken)
    }

    suspend fun pollUpdatedGroupMessages(
        roomId: String,
        username: String,
        lastSeenUpdatedAtIso: String?,
        lastSeenUpdatedAtMillis: Long
    ): List<ChatMessage> = executeWithAuthRetry(username) { idToken ->
        if (!lastSeenUpdatedAtIso.isNullOrBlank()) {
            fetchIncrementalMessagesInternal(roomId, lastSeenUpdatedAtIso, idToken)
        } else {
            fetchBootstrapMessagesInternal(roomId, idToken)
        }
    }

    suspend fun fetchSingleMessage(
        messageId: String,
        username: String
    ): ChatMessage? = executeWithAuthRetry(username) { idToken ->
        fetchSingleMessageInternal(messageId, idToken)
    }

    suspend fun fetchMessageField(
        messageId: String,
        fieldPath: String,
        username: String
    ): String? = executeWithAuthRetry(username) { idToken ->
        fetchMessageFieldInternal(messageId, fieldPath, idToken)
    }

    suspend fun sendMessage(
        roomId: String,
        sender: String,
        text: String,
        mentions: List<String> = emptyList(),
        replyToId: String? = null,
        replyToSender: String? = null,
        replyToPreview: String? = null,
        imageBase64: String? = null,
        audioBase64: String? = null,
        audioDurationSec: Int? = null,
        mode: String = ChatMessageMode.AI,
        track: String? = null,
        documentId: String = FirestoreRepository.generateRandomId()
    ) {
        val normalizedPreview = replyToPreview
            ?.take(ChatInteractionHelper.MAX_REPLY_PREVIEW_CHARS)
            ?.takeIf { it.isNotBlank() }

        val estimatedSize = MediaLimits.estimateFirestoreDocBytes(
            roomId = roomId,
            sender = sender,
            text = text,
            imageBase64 = imageBase64,
            audioBase64 = audioBase64,
            mentions = mentions,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToPreview = normalizedPreview
        )
        if (estimatedSize >= MediaLimits.MAX_FIRESTORE_DOCUMENT_BYTES) {
            throw PayloadTooLargeException()
        }

        val normalizedMode = ChatMessageMode.normalize(mode)
        val normalizedTrack = track?.trim()?.takeIf { it.isNotEmpty() }

        executeWithAuthRetry(sender) { idToken ->
            sendMessageInternal(
                roomId = roomId,
                sender = sender,
                text = text,
                mentions = mentions,
                replyToId = replyToId,
                replyToSender = replyToSender,
                replyToPreview = normalizedPreview,
                imageBase64 = imageBase64,
                audioBase64 = audioBase64,
                audioDurationSec = audioDurationSec,
                mode = normalizedMode,
                track = normalizedTrack,
                docId = documentId,
                idToken = idToken
            )
        }
    }

    suspend fun updateMessageReaction(
        messageId: String,
        username: String,
        reactionKey: String?
    ) {
        executeWithAuthRetry(username) { idToken ->
            patchMessageReactionInternal(
                messageId = messageId,
                username = username,
                reactionKey = reactionKey,
                idToken = idToken
            )
        }
    }

    suspend fun fetchUserProfile(
        targetUsername: String,
        requesterUsername: String = targetUsername
    ): UserProfile? = executeWithAuthRetry(requesterUsername) { idToken ->
        fetchUserProfileInternal(targetUsername, idToken)
    }

    suspend fun fetchAllUserProfiles(requesterUsername: String): List<UserProfile> =
        executeWithAuthRetry(requesterUsername) { idToken ->
            fetchAllUserProfilesInternal(idToken)
        }

    suspend fun saveUserProfile(
        username: String,
        displayName: String,
        photoBase64: String?,
        requesterUsername: String = username
    ): UserProfile {
        val resolvedName = OfficeDirectory.resolveDisplayName(username, displayName)
        executeWithAuthRetry(requesterUsername) { idToken ->
            saveUserProfileInternal(
                username = username,
                displayName = resolvedName,
                photoBase64 = photoBase64,
                idToken = idToken
            )
        }
        return UserProfile(
            username = username,
            displayName = resolvedName,
            photoBase64 = photoBase64?.takeIf { it.isNotBlank() }
        )
    }

    private suspend fun <T> executeWithAuthRetry(
        username: String,
        block: (idToken: String) -> T
    ): T = withContext(Dispatchers.IO) {
        if (FirestoreBackoffTracker.isQuotaCoolingDown()) {
            throw FirebaseRestException(429, FirestoreBackoffTracker.formatBackoffMessage())
        }
        val token = ensureValidIdToken(username, forceRefresh = false)
        try {
            block(token)
        } catch (e: FirebaseRestException) {
            if (e.statusCode == 429 || FirestoreBackoffTracker.isResourceExhausted(e)) {
                FirestoreBackoffTracker.recordQuotaExhausted()
                throw e
            } else if (e.statusCode == 401) {
                sessionStore.invalidateIdToken()
                val freshToken = ensureValidIdToken(username, forceRefresh = true)
                block(freshToken)
            } else {
                throw e
            }
        }
    }

    private suspend fun ensureValidIdToken(username: String, forceRefresh: Boolean): String {
        return tokenMutex.withLock {
            val existing = sessionStore.getTokens()
            val now = System.currentTimeMillis()
            if (!forceRefresh && existing != null && existing.idToken.isNotBlank() &&
                now < existing.expiresAtEpochMs - TOKEN_REFRESH_MARGIN_MS
            ) {
                return@withLock existing.idToken
            }

            val refreshToken = existing?.refreshToken?.takeIf { it.isNotBlank() }
                ?: sessionStore.getRefreshToken()
            if (!refreshToken.isNullOrBlank()) {
                val refreshed = runCatching { refreshIdToken(refreshToken) }.getOrNull()
                if (refreshed != null) {
                    sessionStore.updateTokens(refreshed)
                    return@withLock refreshed.idToken
                }
            }

            val signedIn = performSignInOrSignUp(username)
            sessionStore.saveSession(username, signedIn)
            signedIn.idToken
        }
    }

    private fun performSignInOrSignUp(username: String): AuthTokens {
        val email = "$username@rhmvo.app"
        val password = "rhmvo-$username-office-2026"
        val bodyJson = JSONObject().apply {
            put("email", email)
            put("password", password)
            put("returnSecureToken", true)
        }.toString()

        val signInResponse = postJson(
            url = "$IDENTITY_BASE_URL/accounts:signInWithPassword?key=$FIREBASE_API_KEY",
            jsonBody = bodyJson
        )
        if (signInResponse.isSuccessful) {
            return parseIdentityAuthTokens(signInResponse.body)
        }

        val errorMsg = extractErrorMessage(signInResponse.body)
        if (errorMsg.contains("EMAIL_NOT_FOUND")) {
            val signUpResponse = postJson(
                url = "$IDENTITY_BASE_URL/accounts:signUp?key=$FIREBASE_API_KEY",
                jsonBody = bodyJson
            )
            if (signUpResponse.isSuccessful) {
                return parseIdentityAuthTokens(signUpResponse.body)
            }
            throw FirebaseRestException(
                signUpResponse.code,
                extractErrorMessage(signUpResponse.body).ifBlank { "Sign-up failed" }
            )
        }

        throw FirebaseRestException(
            signInResponse.code,
            errorMsg.ifBlank { "Sign-in failed" }
        )
    }

    private fun refreshIdToken(refreshToken: String): AuthTokens {
        val formBody = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()

        val request = Request.Builder()
            .url("$SECURE_TOKEN_URL?key=$FIREBASE_API_KEY")
            .post(formBody)
            .build()

        val response = executeCall(request)
        if (!response.isSuccessful) {
            throw FirebaseRestException(
                response.code,
                extractErrorMessage(response.body).ifBlank { "Token refresh failed" }
            )
        }
        val json = JSONObject(response.body)
        val idToken = json.optString("id_token")
        val newRefreshToken = json.optString("refresh_token").ifBlank { refreshToken }
        val expiresInSeconds = json.optString("expires_in", "3600").toLongOrNull() ?: 3600L
        if (idToken.isBlank()) {
            throw FirebaseRestException(500, "Missing id_token in refresh response")
        }
        return AuthTokens(
            idToken = idToken,
            refreshToken = newRefreshToken,
            expiresAtEpochMs = System.currentTimeMillis() + expiresInSeconds * 1000L
        )
    }

    private fun fetchMessagesInternal(roomId: String, idToken: String): List<ChatMessage> {
        val firstAttemptOrdered = !useUnorderedQueryFallback
        val queryPayload = buildRoomQueryJson(roomId, includeOrderBy = firstAttemptOrdered)
        val response = postJson(
            url = "$FIRESTORE_BASE_URL:runQuery",
            jsonBody = queryPayload,
            bearerToken = idToken
        )

        if (response.isSuccessful) {
            return parseRunQueryResponse(response.body).takeLast(CHAT_MESSAGES_LIMIT)
        }

        if (firstAttemptOrdered && (response.code == 400 || response.body.contains("index", ignoreCase = true) ||
                response.body.contains("FAILED_PRECONDITION", ignoreCase = true))
        ) {
            useUnorderedQueryFallback = true
            val fallbackPayload = buildRoomQueryJson(roomId, includeOrderBy = false)
            val fallbackResponse = postJson(
                url = "$FIRESTORE_BASE_URL:runQuery",
                jsonBody = fallbackPayload,
                bearerToken = idToken
            )
            if (fallbackResponse.isSuccessful) {
                return parseRunQueryResponse(fallbackResponse.body).takeLast(CHAT_MESSAGES_LIMIT)
            }
            throw FirebaseRestException(
                fallbackResponse.code,
                extractErrorMessage(fallbackResponse.body).ifBlank { "Query failed" }
            )
        }

        throw FirebaseRestException(
            response.code,
            extractErrorMessage(response.body).ifBlank { "Query failed" }
        )
    }

    private fun fetchNewGroupMessagesInternal(
        roomId: String,
        lastSeenCreatedAtIso: String?,
        lastSeenCreatedAtMillis: Long,
        lastSeenMessageId: String?,
        idToken: String
    ): List<ChatMessage> {
        val tryIndexedNewest = !useUnorderedQueryFallback
        val payload = buildNewestGroupMessagesQueryJson(
            roomId = roomId,
            lastSeenCreatedAtIso = lastSeenCreatedAtIso,
            useIndexedNewest = tryIndexedNewest
        )
        val response = postJson(
            url = "$FIRESTORE_BASE_URL:runQuery",
            jsonBody = payload,
            bearerToken = idToken
        )

        if (response.isSuccessful) {
            val parsed = parseRunQueryResponse(response.body)
            return filterNewMessages(parsed, lastSeenCreatedAtMillis, lastSeenMessageId)
        }

        if (tryIndexedNewest && (response.code == 400 || response.body.contains("index", ignoreCase = true) ||
                response.body.contains("FAILED_PRECONDITION", ignoreCase = true))
        ) {
            useUnorderedQueryFallback = true
            val fallbackPayload = buildNewestGroupMessagesQueryJson(
                roomId = roomId,
                lastSeenCreatedAtIso = lastSeenCreatedAtIso,
                useIndexedNewest = false
            )
            val fallbackResponse = postJson(
                url = "$FIRESTORE_BASE_URL:runQuery",
                jsonBody = fallbackPayload,
                bearerToken = idToken
            )
            if (fallbackResponse.isSuccessful) {
                val parsed = parseRunQueryResponse(fallbackResponse.body)
                return filterNewMessages(parsed, lastSeenCreatedAtMillis, lastSeenMessageId)
            }
            throw FirebaseRestException(
                fallbackResponse.code,
                extractErrorMessage(fallbackResponse.body).ifBlank { "Query failed" }
            )
        }

        throw FirebaseRestException(
            response.code,
            extractErrorMessage(response.body).ifBlank { "Query failed" }
        )
    }

    private fun fetchBootstrapMessagesInternal(roomId: String, idToken: String): List<ChatMessage> {
        val payload = ChatSyncHelper.buildBootstrapQueryJson(
            roomId = roomId,
            orderByField = "updatedAt",
            limit = ChatSyncHelper.BATCH_LIMIT
        )
        val response = postJson(
            url = "$FIRESTORE_BASE_URL:runQuery",
            jsonBody = payload,
            bearerToken = idToken
        )

        if (response.isSuccessful) {
            val parsed = parseRunQueryResponse(response.body)
            if (parsed.isNotEmpty()) {
                return parsed
            }
            // Fall back to createdAt order if room has old messages without updatedAt field
            val fallbackPayload = ChatSyncHelper.buildBootstrapQueryJson(
                roomId = roomId,
                orderByField = "createdAt",
                limit = ChatSyncHelper.BATCH_LIMIT
            )
            val fallbackResponse = postJson(
                url = "$FIRESTORE_BASE_URL:runQuery",
                jsonBody = fallbackPayload,
                bearerToken = idToken
            )
            if (fallbackResponse.isSuccessful) {
                return parseRunQueryResponse(fallbackResponse.body)
            }
            return parsed
        }

        if (response.code == 400 || response.body.contains("index", ignoreCase = true) ||
            response.body.contains("FAILED_PRECONDITION", ignoreCase = true)
        ) {
            val fallbackPayload = ChatSyncHelper.buildBootstrapQueryJson(
                roomId = roomId,
                orderByField = "createdAt",
                limit = ChatSyncHelper.BATCH_LIMIT
            )
            val fallbackResponse = postJson(
                url = "$FIRESTORE_BASE_URL:runQuery",
                jsonBody = fallbackPayload,
                bearerToken = idToken
            )
            if (fallbackResponse.isSuccessful) {
                return parseRunQueryResponse(fallbackResponse.body)
            }
        }

        throw FirebaseRestException(
            response.code,
            extractErrorMessage(response.body).ifBlank { "Bootstrap query failed" }
        )
    }

    private fun fetchIncrementalMessagesInternal(
        roomId: String,
        cursorIso: String,
        idToken: String
    ): List<ChatMessage> {
        val payload = ChatSyncHelper.buildIncrementalQueryJson(
            roomId = roomId,
            cursorIso = cursorIso,
            limit = ChatSyncHelper.BATCH_LIMIT
        )
        val response = postJson(
            url = "$FIRESTORE_BASE_URL:runQuery",
            jsonBody = payload,
            bearerToken = idToken
        )

        if (response.isSuccessful) {
            return parseRunQueryResponse(response.body)
        }

        if (response.code == 400 || response.body.contains("index", ignoreCase = true) ||
            response.body.contains("FAILED_PRECONDITION", ignoreCase = true)
        ) {
            val singleFieldPayload = ChatSyncHelper.buildSingleFieldIncrementalQueryJson(
                cursorIso = cursorIso,
                limit = ChatSyncHelper.BATCH_LIMIT
            )
            val fallbackResponse = postJson(
                url = "$FIRESTORE_BASE_URL:runQuery",
                jsonBody = singleFieldPayload,
                bearerToken = idToken
            )
            if (fallbackResponse.isSuccessful) {
                val parsed = parseRunQueryResponse(fallbackResponse.body)
                return parsed.filter { it.roomId.isBlank() || it.roomId == roomId }
            }
            throw FirebaseRestException(
                fallbackResponse.code,
                extractErrorMessage(fallbackResponse.body).ifBlank { "Incremental query failed" }
            )
        }

        throw FirebaseRestException(
            response.code,
            extractErrorMessage(response.body).ifBlank { "Incremental query failed" }
        )
    }

    private fun fetchSingleMessageInternal(messageId: String, idToken: String): ChatMessage? {
        val response = getJson("$FIRESTORE_BASE_URL/messages/$messageId", bearerToken = idToken)
        if (!response.isSuccessful || response.body.isBlank()) return null
        val doc = JSONObject(response.body)
        return parseSingleMessageDoc(doc)
    }

    private fun fetchMessageFieldInternal(messageId: String, fieldPath: String, idToken: String): String? {
        val url = if (fieldPath == "imageBase64") {
            "$FIRESTORE_BASE_URL/messages/$messageId?mask.fieldPaths=imageBase64&mask.fieldPaths=imageUrl&mask.fieldPaths=image&mask.fieldPaths=mediaUrl"
        } else {
            "$FIRESTORE_BASE_URL/messages/$messageId?mask.fieldPaths=$fieldPath"
        }
        val response = getJson(url, bearerToken = idToken)
        if (!response.isSuccessful || response.body.isBlank()) return null
        val doc = JSONObject(response.body)
        val fields = doc.optJSONObject("fields") ?: return null
        if (fieldPath == "imageBase64") {
            return extractImageFieldFromJson(fields)
        }
        val fieldObj = fields.optJSONObject(fieldPath) ?: return null
        return (fieldObj.optString("stringValue").takeIf { it.isNotBlank() }
            ?: fieldObj.optString("bytesValue").takeIf { it.isNotBlank() })
    }

    private fun sendMessageInternal(
        roomId: String,
        sender: String,
        text: String,
        mentions: List<String>,
        replyToId: String?,
        replyToSender: String?,
        replyToPreview: String?,
        imageBase64: String?,
        audioBase64: String?,
        audioDurationSec: Int?,
        mode: String,
        track: String?,
        docId: String,
        idToken: String
    ) {
        val commitJson = buildCommitMessageJson(
            docId = docId,
            roomId = roomId,
            sender = sender,
            text = text,
            mentions = mentions,
            replyToId = replyToId,
            replyToSender = replyToSender,
            replyToPreview = replyToPreview,
            imageBase64 = imageBase64,
            audioBase64 = audioBase64,
            audioDurationSec = audioDurationSec,
            mode = mode,
            track = track
        )

        val response = postJson(
            url = "$FIRESTORE_BASE_URL:commit",
            jsonBody = commitJson,
            bearerToken = idToken
        )

        if (!response.isSuccessful) {
            throw FirebaseRestException(
                response.code,
                extractErrorMessage(response.body).ifBlank { "Commit failed" }
            )
        }
    }

    private fun patchMessageReactionInternal(
        messageId: String,
        username: String,
        reactionKey: String?,
        idToken: String
    ) {
        val patchUrl = buildReactionPatchUrl(messageId = messageId, username = username)
        val patchBody = buildReactionPatchBodyJson(username = username, reactionKey = reactionKey)
        val response = patchJson(
            url = patchUrl,
            jsonBody = patchBody,
            bearerToken = idToken
        )
        if (!response.isSuccessful) {
            throw FirebaseRestException(
                response.code,
                extractErrorMessage(response.body).ifBlank { "Reaction patch failed" }
            )
        }
    }

    private fun fetchUserProfileInternal(username: String, idToken: String): UserProfile? {
        val response = getJson(
            url = "$FIRESTORE_BASE_URL/users/$username",
            bearerToken = idToken
        )
        if (response.code == 404) {
            return null
        }
        if (!response.isSuccessful) {
            throw FirebaseRestException(
                response.code,
                extractErrorMessage(response.body).ifBlank { "Profile fetch failed" }
            )
        }
        return parseUserProfileDocument(JSONObject(response.body))
    }

    private fun fetchAllUserProfilesInternal(idToken: String): List<UserProfile> {
        val response = getJson(
            url = "$FIRESTORE_BASE_URL/users?pageSize=20",
            bearerToken = idToken
        )
        if (response.code == 404) {
            return emptyList()
        }
        if (!response.isSuccessful) {
            throw FirebaseRestException(
                response.code,
                extractErrorMessage(response.body).ifBlank { "Profiles list failed" }
            )
        }
        if (response.body.isBlank()) return emptyList()
        val json = JSONObject(response.body)
        val docs = json.optJSONArray("documents") ?: return emptyList()
        val profiles = ArrayList<UserProfile>(docs.length())
        for (i in 0 until docs.length()) {
            val doc = docs.optJSONObject(i) ?: continue
            parseUserProfileDocument(doc)?.let { profiles.add(it) }
        }
        return profiles
    }

    private fun saveUserProfileInternal(
        username: String,
        displayName: String,
        photoBase64: String?,
        idToken: String
    ) {
        val commitJson = buildSaveUserProfileJson(
            username = username,
            displayName = displayName,
            photoBase64 = photoBase64
        )
        val response = postJson(
            url = "$FIRESTORE_BASE_URL:commit",
            jsonBody = commitJson,
            bearerToken = idToken
        )
        if (!response.isSuccessful) {
            throw FirebaseRestException(
                response.code,
                extractErrorMessage(response.body).ifBlank { "Profile save failed" }
            )
        }
    }

    private fun buildRoomQueryJson(roomId: String, includeOrderBy: Boolean): String {
        val structuredQuery = JSONObject().apply {
            put("from", JSONArray().put(JSONObject().put("collectionId", "messages")))
            put(
                "where",
                JSONObject().put(
                    "fieldFilter",
                    JSONObject().apply {
                        put("field", JSONObject().put("fieldPath", "roomId"))
                        put("op", "EQUAL")
                        put("value", JSONObject().put("stringValue", roomId))
                    }
                )
            )
            if (includeOrderBy) {
                put(
                    "orderBy",
                    JSONArray().put(
                        JSONObject().apply {
                            put("field", JSONObject().put("fieldPath", "createdAt"))
                            put("direction", "DESCENDING")
                        }
                    )
                )
                put("limit", CHAT_MESSAGES_LIMIT)
            }
        }
        return JSONObject().put("structuredQuery", structuredQuery).toString()
    }

    private fun parseRunQueryResponse(rawBody: String): List<ChatMessage> {
        return parseMessagesFromRunQueryJson(rawBody)
    }

    private fun parseIdentityAuthTokens(rawBody: String): AuthTokens {
        val json = JSONObject(rawBody)
        val idToken = json.optString("idToken")
        val refreshToken = json.optString("refreshToken")
        val expiresInSeconds = json.optString("expiresIn", "3600").toLongOrNull() ?: 3600L
        if (idToken.isBlank()) {
            throw FirebaseRestException(500, "Missing idToken in auth response")
        }
        return AuthTokens(
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtEpochMs = System.currentTimeMillis() + expiresInSeconds * 1000L
        )
    }

    private fun extractErrorMessage(rawBody: String): String {
        if (rawBody.isBlank()) return ""
        return runCatching {
            val trimmed = rawBody.trim()
            val errorObj = if (trimmed.startsWith("[")) {
                JSONArray(trimmed).optJSONObject(0)?.optJSONObject("error")
            } else {
                JSONObject(trimmed).optJSONObject("error")
            }
            val status = errorObj?.optString("status").orEmpty().trim()
            val message = errorObj?.optString("message").orEmpty().trim()
            when {
                status.isNotEmpty() && message.isNotEmpty() && !message.contains(status, ignoreCase = true) ->
                    "$status: $message"
                message.isNotEmpty() -> message
                status.isNotEmpty() -> status
                else -> ""
            }
        }.getOrDefault("")
    }

    private data class HttpResult(
        val code: Int,
        val isSuccessful: Boolean,
        val body: String
    )

    private fun postJson(
        url: String,
        jsonBody: String,
        bearerToken: String? = null
    ): HttpResult {
        val requestBuilder = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .header("Content-Type", "application/json; charset=utf-8")

        if (!bearerToken.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $bearerToken")
        }

        return executeCall(requestBuilder.build())
    }

    private fun patchJson(
        url: String,
        jsonBody: String,
        bearerToken: String? = null
    ): HttpResult {
        val requestBuilder = Request.Builder()
            .url(url)
            .patch(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
            .header("Content-Type", "application/json; charset=utf-8")

        if (!bearerToken.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $bearerToken")
        }

        return executeCall(requestBuilder.build())
    }

    private fun getJson(
        url: String,
        bearerToken: String? = null
    ): HttpResult {
        val requestBuilder = Request.Builder()
            .url(url)
            .get()

        if (!bearerToken.isNullOrBlank()) {
            requestBuilder.header("Authorization", "Bearer $bearerToken")
        }

        return executeCall(requestBuilder.build())
    }

    private fun executeCall(request: Request): HttpResult {
        try {
            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 429 || bodyStr.contains("RESOURCE_EXHAUSTED", ignoreCase = true)) {
                    FirestoreBackoffTracker.recordQuotaExhausted()
                }
                return HttpResult(
                    code = response.code,
                    isSuccessful = response.isSuccessful,
                    body = bodyStr
                )
            }
        } catch (e: UnknownHostException) {
            throw FirebaseRestException(
                statusCode = -1,
                message = e.message ?: "Unknown host",
                networkKind = NetworkErrorKind.UNKNOWN_HOST
            )
        } catch (e: SocketTimeoutException) {
            throw FirebaseRestException(
                statusCode = -1,
                message = e.message ?: "Request timed out",
                networkKind = NetworkErrorKind.TIMEOUT
            )
        } catch (e: IOException) {
            throw FirebaseRestException(
                statusCode = -1,
                message = e.message ?: "Network error",
                networkKind = NetworkErrorKind.CONNECTIVITY
            )
        }
    }

    companion object {
        private const val FIREBASE_API_KEY = "AIzaSyDIqMlGDV2-8x7ltCt36odRH5u3L5bT1ZY"
        private const val PROJECT_ID = "iron-watch-d0w9t"
        private const val DATABASE_ID = "ai-studio-36bd1394-923e-483a-9fe9-1a02e24de53c"

        private const val IDENTITY_BASE_URL = "https://identitytoolkit.googleapis.com/v1"
        private const val SECURE_TOKEN_URL = "https://securetoken.googleapis.com/v1/token"
        private const val FIRESTORE_DOC_PREFIX =
            "projects/$PROJECT_ID/databases/$DATABASE_ID/documents"
        private const val FIRESTORE_BASE_URL =
            "https://firestore.googleapis.com/v1/$FIRESTORE_DOC_PREFIX"

        internal const val CHAT_MESSAGES_LIMIT = 50
        internal const val CONNECT_TIMEOUT_SEC = 15L
        internal const val READ_TIMEOUT_SEC = 60L
        internal const val WRITE_TIMEOUT_SEC = 60L
        private const val TOKEN_REFRESH_MARGIN_MS = 120_000L
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SEC, TimeUnit.SECONDS)
            .writeTimeout(WRITE_TIMEOUT_SEC, TimeUnit.SECONDS)
            .build()

        internal fun buildCommitMessageJson(
            docId: String,
            roomId: String,
            sender: String,
            text: String,
            mentions: List<String> = emptyList(),
            replyToId: String? = null,
            replyToSender: String? = null,
            replyToPreview: String? = null,
            imageBase64: String? = null,
            audioBase64: String? = null,
            audioDurationSec: Int? = null,
            mode: String = ChatMessageMode.AI,
            track: String? = null
        ): String {
            val documentName = "$FIRESTORE_DOC_PREFIX/messages/$docId"
            val mentionsArrayJson = formatMentionsArrayValueJson(mentions)
            val hasImage = !imageBase64.isNullOrBlank()
            val hasAudio = !audioBase64.isNullOrBlank()
            val normalizedMode = ChatMessageMode.normalize(mode)
            val nowIso = TimestampUtils.nowIso()

            val fieldParts = mutableListOf<String>()
            fieldParts.add(""""roomId":{"stringValue":"${escapeJson(roomId)}"}""")
            fieldParts.add(""""sender":{"stringValue":"${escapeJson(sender)}"}""")
            fieldParts.add(""""text":{"stringValue":"${escapeJson(text)}"}""")
            fieldParts.add(""""mode":{"stringValue":"${escapeJson(normalizedMode)}"}""")
            // Track routing is embedded directly in text ("المسار: ...") so commits strictly match Firestore rules keys
            fieldParts.add(""""hasImage":{"booleanValue":$hasImage}""")
            fieldParts.add(""""hasAudio":{"booleanValue":$hasAudio}""")
            fieldParts.add(""""createdAt":{"timestampValue":"$nowIso"}""")
            fieldParts.add(""""updatedAt":{"timestampValue":"$nowIso"}""")

            if (mentionsArrayJson != null) {
                fieldParts.add(""""mentions":$mentionsArrayJson""")
            }
            if (!replyToId.isNullOrBlank()) {
                fieldParts.add(""""replyToId":{"stringValue":"${escapeJson(replyToId)}"}""")
                if (!replyToSender.isNullOrBlank()) {
                    fieldParts.add(""""replyToSender":{"stringValue":"${escapeJson(replyToSender)}"}""")
                }
                if (!replyToPreview.isNullOrBlank()) {
                    val preview = replyToPreview.take(ChatInteractionHelper.MAX_REPLY_PREVIEW_CHARS)
                    fieldParts.add(""""replyToPreview":{"stringValue":"${escapeJson(preview)}"}""")
                }
            }
            if (!imageBase64.isNullOrBlank()) {
                fieldParts.add(""""imageBase64":{"stringValue":"${escapeJson(imageBase64)}"}""")
            }
            if (!audioBase64.isNullOrBlank()) {
                fieldParts.add(""""audioBase64":{"stringValue":"${escapeJson(audioBase64)}"}""")
                if (audioDurationSec != null) {
                    fieldParts.add(""""audioDurationSec":{"integerValue":"$audioDurationSec"}""")
                }
            }

            val fieldsJson = fieldParts.joinToString(",")
            return """{"writes":[{"update":{"name":"$documentName","fields":{$fieldsJson}},"updateTransforms":[{"fieldPath":"createdAt","setToServerValue":"REQUEST_TIME"},{"fieldPath":"updatedAt","setToServerValue":"REQUEST_TIME"}]}]}"""
        }

        internal fun parseSingleMessageDoc(doc: JSONObject): ChatMessage? {
            val fullName = doc.optString("name")
            val docId = fullName.substringAfterLast('/', fullName)
            val fields = doc.optJSONObject("fields") ?: return null

            val roomId = fields.optJSONObject("roomId")?.optString("stringValue").orEmpty()
            val sender = fields.optJSONObject("sender")?.optString("stringValue").orEmpty()
            val text = fields.optJSONObject("text")?.optString("stringValue").orEmpty()
            val mentions = parseMentionsArrayValueJson(fields.optJSONObject("mentions")?.toString())
            val replyToId = fields.optJSONObject("replyToId")
                ?.optString("stringValue")
                ?.takeIf { it.isNotBlank() }
            val replyToSender = fields.optJSONObject("replyToSender")
                ?.optString("stringValue")
                ?.takeIf { it.isNotBlank() }
            val replyToPreview = fields.optJSONObject("replyToPreview")
                ?.optString("stringValue")
                ?.takeIf { it.isNotBlank() }
            val reactions = parseReactionsMapFieldJson(fields.optJSONObject("reactions")?.toString())
            val imageBase64 = extractImageFieldFromJson(fields)
            val audioBase64 = (fields.optJSONObject("audioBase64")?.optString("stringValue")
                ?.takeIf { it.isNotBlank() }
                ?: fields.optJSONObject("audioBase64")?.optString("bytesValue")?.takeIf { it.isNotBlank() })
            val hasImage = when {
                fields.has("hasImage") -> fields.optJSONObject("hasImage")?.optBoolean("booleanValue", false) ?: false
                else -> !imageBase64.isNullOrBlank()
            }
            val hasAudio = when {
                fields.has("hasAudio") -> fields.optJSONObject("hasAudio")?.optBoolean("booleanValue", false) ?: false
                else -> !audioBase64.isNullOrBlank()
            }
            val durationObj = fields.optJSONObject("audioDurationSec")
            val audioDurationSec = when {
                durationObj == null -> null
                durationObj.has("integerValue") ->
                    durationObj.optString("integerValue").toIntOrNull()
                durationObj.has("doubleValue") ->
                    durationObj.optDouble("doubleValue").toInt()
                else -> null
            }

            val createdAtIso = fields.optJSONObject("createdAt")?.optString("timestampValue")
                ?.takeIf { it.isNotBlank() }
                ?: doc.optString("createTime")

            val updatedAtIso = fields.optJSONObject("updatedAt")?.optString("timestampValue")
                ?.takeIf { it.isNotBlank() }
                ?: doc.optString("updateTime").takeIf { it.isNotBlank() }
                ?: createdAtIso

            if (text.isBlank() && imageBase64 == null && audioBase64 == null && sender.isBlank() && !hasImage && !hasAudio) {
                return null
            }

            val createdAtMillis = TimestampUtils.parseIsoToMillis(createdAtIso)
            val updatedAtMillis = TimestampUtils.parseIsoToMillis(updatedAtIso).takeIf { it > 0L }
                ?: createdAtMillis
            val mode = ChatMessageMode.normalize(fields.optJSONObject("mode")?.optString("stringValue"))
            val track = fields.optJSONObject("track")?.optString("stringValue")?.takeIf { it.isNotBlank() }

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

        private fun extractImageFieldFromJson(fields: JSONObject): String? {
            val candidateKeys = listOf("imageBase64", "imageUrl", "image", "photoBase64", "mediaUrl", "attachmentUrl")
            for (key in candidateKeys) {
                val obj = fields.optJSONObject(key) ?: continue
                val str = obj.optString("stringValue").trim()
                if (str.isNotEmpty()) return str
                val bytes = obj.optString("bytesValue").trim()
                if (bytes.isNotEmpty()) return bytes
            }
            return null
        }

        internal fun parseMessagesFromRunQueryJson(rawBody: String): List<ChatMessage> {
            if (rawBody.isBlank()) return emptyList()
            val results = JSONArray(rawBody)
            val parsed = ArrayList<ChatMessage>(results.length())
            for (i in 0 until results.length()) {
                val entry = results.optJSONObject(i) ?: continue
                val doc = entry.optJSONObject("document") ?: continue
                val message = parseSingleMessageDoc(doc) ?: continue
                parsed.add(message)
            }
            return parsed.sortedWith(compareBy<ChatMessage> { it.createdAtMillis }.thenBy { it.id })
        }

        internal fun formatMentionsArrayValueJson(mentions: List<String>): String? {
            val cleaned = mentions
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
            if (cleaned.isEmpty()) return null
            val valuesJson = cleaned.joinToString(separator = ",") { username ->
                """{"stringValue":"${escapeJson(username)}"}"""
            }
            return """{"arrayValue":{"values":[$valuesJson]}}"""
        }

        internal fun buildReactionPatchUrl(messageId: String, username: String): String {
            return "$FIRESTORE_BASE_URL/messages/$messageId?updateMask.fieldPaths=reactions.$username&updateMask.fieldPaths=updatedAt"
        }

        internal fun buildReactionPatchBodyJson(
            username: String,
            reactionKey: String?,
            updatedAtIso: String = TimestampUtils.nowIso()
        ): String {
            val safeUpdatedIso = escapeJson(updatedAtIso)
            if (reactionKey.isNullOrBlank()) {
                return """{"fields":{"updatedAt":{"timestampValue":"$safeUpdatedIso"}}}"""
            }
            val safeUser = escapeJson(username)
            val safeKey = escapeJson(reactionKey)
            return """{"fields":{"reactions":{"mapValue":{"fields":{"$safeUser":{"stringValue":"$safeKey"}}}},"updatedAt":{"timestampValue":"$safeUpdatedIso"}}}"""
        }

        private val STRING_VALUE_REGEX = Regex(""""stringValue"\s*:\s*"((?:\\.|[^"\\])*)"""")
        private val MAP_ENTRY_REGEX =
            Regex(""""((?:\\.|[^"\\])*)"\s*:\s*\{\s*"stringValue"\s*:\s*"((?:\\.|[^"\\])*)"\s*\}""")

        internal fun parseMentionsArrayValueJson(mentionsFieldJson: String?): List<String> {
            if (mentionsFieldJson.isNullOrBlank()) return emptyList()
            val valuesIdx = mentionsFieldJson.indexOf("\"values\"")
            if (valuesIdx < 0) return emptyList()
            val arrayStart = mentionsFieldJson.indexOf('[', startIndex = valuesIdx)
            val arrayEnd = mentionsFieldJson.indexOf(']', startIndex = arrayStart.coerceAtLeast(0))
            if (arrayStart < 0 || arrayEnd <= arrayStart) return emptyList()
            val slice = mentionsFieldJson.substring(arrayStart, arrayEnd + 1)
            return STRING_VALUE_REGEX.findAll(slice)
                .map { match -> unescapeJson(match.groupValues[1]).trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .toList()
        }

        internal fun parseReactionsMapFieldJson(reactionsFieldJson: String?): Map<String, String> {
            if (reactionsFieldJson.isNullOrBlank()) return emptyMap()
            val fieldsIdx = reactionsFieldJson.indexOf("\"fields\"")
            if (fieldsIdx < 0) return emptyMap()
            val braceStart = reactionsFieldJson.indexOf('{', startIndex = fieldsIdx)
            if (braceStart < 0) return emptyMap()
            val slice = reactionsFieldJson.substring(braceStart)
            val result = LinkedHashMap<String, String>()
            for (match in MAP_ENTRY_REGEX.findAll(slice)) {
                val userKey = unescapeJson(match.groupValues[1]).trim()
                val reactionValue = unescapeJson(match.groupValues[2]).trim()
                if (userKey.isNotEmpty() && reactionValue.isNotEmpty()) {
                    result[userKey] = reactionValue
                }
            }
            return result
        }

        private fun escapeJson(value: String): String =
            value.replace("\\", "\\\\").replace("\"", "\\\"")

        private fun unescapeJson(value: String): String =
            value.replace("\\\"", "\"").replace("\\\\", "\\")

        internal fun buildPollingSelectProjectionJson(): JSONObject {
            return JSONObject().put(
                "fields",
                JSONArray().apply {
                    put(JSONObject().put("fieldPath", "roomId"))
                    put(JSONObject().put("fieldPath", "sender"))
                    put(JSONObject().put("fieldPath", "text"))
                    put(JSONObject().put("fieldPath", "mentions"))
                    put(JSONObject().put("fieldPath", "replyToId"))
                    put(JSONObject().put("fieldPath", "replyToSender"))
                    put(JSONObject().put("fieldPath", "replyToPreview"))
                    put(JSONObject().put("fieldPath", "reactions"))
                    put(JSONObject().put("fieldPath", "audioDurationSec"))
                    put(JSONObject().put("fieldPath", "createdAt"))
                    put(JSONObject().put("fieldPath", "updatedAt"))
                }
            )
        }

        internal fun buildPollingMessagesQueryJson(
            roomId: String,
            lastSeenUpdatedAtIso: String?,
            limitCount: Int = 20,
            includeOrderBy: Boolean = true
        ): String {
            val roomFilter = JSONObject().put(
                "fieldFilter",
                JSONObject().apply {
                    put("field", JSONObject().put("fieldPath", "roomId"))
                    put("op", "EQUAL")
                    put("value", JSONObject().put("stringValue", roomId))
                }
            )

            val structuredQuery = JSONObject().apply {
                put("from", JSONArray().put(JSONObject().put("collectionId", "messages")))
                put("select", buildPollingSelectProjectionJson())
                if (!lastSeenUpdatedAtIso.isNullOrBlank()) {
                    val updatedAfterFilter = JSONObject().put(
                        "fieldFilter",
                        JSONObject().apply {
                            put("field", JSONObject().put("fieldPath", "updatedAt"))
                            put("op", "GREATER_THAN")
                            put("value", JSONObject().put("timestampValue", lastSeenUpdatedAtIso))
                        }
                    )
                    put(
                        "where",
                        JSONObject().put(
                            "compositeFilter",
                            JSONObject().apply {
                                put("op", "AND")
                                put("filters", JSONArray().put(roomFilter).put(updatedAfterFilter))
                            }
                        )
                    )
                } else {
                    put("where", roomFilter)
                }
                if (includeOrderBy) {
                    put(
                        "orderBy",
                        JSONArray().put(
                            JSONObject().apply {
                                put("field", JSONObject().put("fieldPath", "updatedAt"))
                                put("direction", "ASCENDING")
                            }
                        )
                    )
                }
                put("limit", limitCount)
            }
            return JSONObject().put("structuredQuery", structuredQuery).toString()
        }

        internal fun filterUpdatedMessages(
            messages: List<ChatMessage>,
            lastSeenUpdatedAtMillis: Long
        ): List<ChatMessage> {
            return messages
                .filter { it.updatedAtMillis > lastSeenUpdatedAtMillis }
                .sortedWith(compareBy<ChatMessage> { it.updatedAtMillis }.thenBy { it.id })
        }

        internal fun buildNewestGroupMessagesQueryJson(
            roomId: String,
            lastSeenCreatedAtIso: String?,
            useIndexedNewest: Boolean,
            limitCount: Int = 20
        ): String {
            val roomFilter = JSONObject().put(
                "fieldFilter",
                JSONObject().apply {
                    put("field", JSONObject().put("fieldPath", "roomId"))
                    put("op", "EQUAL")
                    put("value", JSONObject().put("stringValue", roomId))
                }
            )

            val structuredQuery = JSONObject().apply {
                put("from", JSONArray().put(JSONObject().put("collectionId", "messages")))
                if (useIndexedNewest && !lastSeenCreatedAtIso.isNullOrBlank()) {
                    val createdAfterFilter = JSONObject().put(
                        "fieldFilter",
                        JSONObject().apply {
                            put("field", JSONObject().put("fieldPath", "createdAt"))
                            put("op", "GREATER_THAN")
                            put("value", JSONObject().put("timestampValue", lastSeenCreatedAtIso))
                        }
                    )
                    put(
                        "where",
                        JSONObject().put(
                            "compositeFilter",
                            JSONObject().apply {
                                put("op", "AND")
                                put("filters", JSONArray().put(roomFilter).put(createdAfterFilter))
                            }
                        )
                    )
                } else {
                    put("where", roomFilter)
                }
                if (useIndexedNewest) {
                    put(
                        "orderBy",
                        JSONArray().put(
                            JSONObject().apply {
                                put("field", JSONObject().put("fieldPath", "createdAt"))
                                put("direction", "DESCENDING")
                            }
                        )
                    )
                    put("limit", limitCount)
                }
            }
            return JSONObject().put("structuredQuery", structuredQuery).toString()
        }

        internal fun filterNewMessages(
            messages: List<ChatMessage>,
            lastSeenCreatedAtMillis: Long,
            lastSeenMessageId: String?
        ): List<ChatMessage> {
            return messages
                .filter { msg ->
                    msg.createdAtMillis > lastSeenCreatedAtMillis ||
                        (msg.createdAtMillis == lastSeenCreatedAtMillis &&
                            msg.createdAtMillis > 0L &&
                            msg.id != lastSeenMessageId)
                }
                .sortedWith(compareBy<ChatMessage> { it.createdAtMillis }.thenBy { it.id })
        }

        internal fun buildSaveUserProfileJson(
            username: String,
            displayName: String,
            photoBase64: String?
        ): String {
            val documentName = "$FIRESTORE_DOC_PREFIX/users/$username"
            val fieldsObj = JSONObject().apply {
                put("displayName", JSONObject().put("stringValue", displayName))
                put("photoBase64", JSONObject().put("stringValue", photoBase64.orEmpty()))
            }

            return JSONObject().apply {
                put(
                    "writes",
                    JSONArray().put(
                        JSONObject().apply {
                            put(
                                "update",
                                JSONObject().apply {
                                    put("name", documentName)
                                    put("fields", fieldsObj)
                                }
                            )
                            put(
                                "updateTransforms",
                                JSONArray().put(
                                    JSONObject().apply {
                                        put("fieldPath", "updatedAt")
                                        put("setToServerValue", "REQUEST_TIME")
                                    }
                                )
                            )
                        }
                    )
                )
            }.toString()
        }

        internal fun parseUserProfileDocument(doc: JSONObject): UserProfile? {
            val fullName = doc.optString("name")
            val username = fullName.substringAfterLast('/', "").trim()
            if (username.isEmpty()) return null
            val fields = doc.optJSONObject("fields") ?: return null
            val rawDisplayName = fields.optJSONObject("displayName")?.optString("stringValue")
            val photoBase64 = fields.optJSONObject("photoBase64")
                ?.optString("stringValue")
                ?.takeIf { it.isNotBlank() }

            return UserProfile(
                username = username,
                displayName = OfficeDirectory.resolveDisplayName(username, rawDisplayName),
                photoBase64 = photoBase64
            )
        }
    }
}
