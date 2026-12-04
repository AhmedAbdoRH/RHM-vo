package com.rhmvo.office.data

import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.model.UserProfile
import java.security.SecureRandom

class FirestoreRepository(
    private val restClient: FirebaseRestClient
) {
    private val PING_URL = "https://script.google.com/macros/s/AKfycbzGEQHYgyCQxl21s3YrOcviLnc1RFVovU5YXK4mDhwMKuuvo2SEIPkN2ZsjXz1xGrR1dA/exec"
    private val PING_KEY = "8A4t41ox39IEJgqd5OQDaeoNBhy2S86k"
    suspend fun fetchMessages(roomId: String, username: String): List<ChatMessage> {
        return restClient.fetchMessages(roomId = roomId, username = username)
    }

    suspend fun fetchBootstrapMessages(roomId: String, username: String): List<ChatMessage> {
        return restClient.fetchBootstrapMessages(roomId = roomId, username = username)
    }

    suspend fun fetchIncrementalMessages(
        roomId: String,
        username: String,
        cursorIso: String
    ): List<ChatMessage> {
        return restClient.fetchIncrementalMessages(
            roomId = roomId,
            username = username,
            cursorIso = cursorIso
        )
    }

    suspend fun fetchNewGroupMessages(
        username: String,
        lastSeenCreatedAtIso: String?,
        lastSeenCreatedAtMillis: Long,
        lastSeenMessageId: String?
    ): List<ChatMessage> {
        return restClient.fetchNewGroupMessagesSince(
            roomId = OfficeDirectory.GROUP_ROOM_ID,
            username = username,
            lastSeenCreatedAtIso = lastSeenCreatedAtIso,
            lastSeenCreatedAtMillis = lastSeenCreatedAtMillis,
            lastSeenMessageId = lastSeenMessageId
        )
    }

    suspend fun pollUpdatedGroupMessages(
        username: String,
        lastSeenUpdatedAtIso: String?,
        lastSeenUpdatedAtMillis: Long
    ): List<ChatMessage> {
        return restClient.pollUpdatedGroupMessages(
            roomId = OfficeDirectory.GROUP_ROOM_ID,
            username = username,
            lastSeenUpdatedAtIso = lastSeenUpdatedAtIso,
            lastSeenUpdatedAtMillis = lastSeenUpdatedAtMillis
        )
    }

    suspend fun fetchSingleMessage(
        messageId: String,
        username: String
    ): ChatMessage? {
        return restClient.fetchSingleMessage(
            messageId = messageId,
            username = username
        )
    }

    suspend fun fetchMessageField(
        messageId: String,
        fieldPath: String,
        username: String
    ): String? {
        return restClient.fetchMessageField(
            messageId = messageId,
            fieldPath = fieldPath,
            username = username
        )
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
        documentId: String = generateRandomId()
    ) {
        restClient.sendMessage(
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
            track = track,
            documentId = documentId
        )
        firePing(text, mentions)
    }

    private fun firePing(text: String, mentions: List<String> = emptyList()) {
        try {
            val hasMention = text.contains("@Bo7sen") ||
                mentions.contains(OfficeDirectory.ASSISTANT_USERNAME)
            val client = okhttp3.OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val formBody = okhttp3.FormBody.Builder()
                .add("k", PING_KEY)
                .add("m", if (hasMention) "2" else "1")
                .build()
            val request = okhttp3.Request.Builder()
                .url(PING_URL)
                .post(formBody)
                .build()
            Thread {
                try {
                    client.newCall(request).execute().close()
                } catch (ignored: Throwable) {
                }
            }.start()
        } catch (ignored: Throwable) {
        }
    }

    suspend fun updateMessageReaction(
        messageId: String,
        username: String,
        reactionKey: String?
    ) {
        restClient.updateMessageReaction(
            messageId = messageId,
            username = username,
            reactionKey = reactionKey
        )
    }

    suspend fun fetchUserProfile(username: String): UserProfile? {
        return restClient.fetchUserProfile(targetUsername = username, requesterUsername = username)
    }

    suspend fun fetchAllUserProfiles(requesterUsername: String): List<UserProfile> {
        return restClient.fetchAllUserProfiles(requesterUsername = requesterUsername)
    }

    suspend fun saveUserProfile(
        username: String,
        displayName: String,
        photoBase64: String?,
        requesterUsername: String = username
    ): UserProfile {
        return restClient.saveUserProfile(
            username = username,
            displayName = displayName,
            photoBase64 = photoBase64,
            requesterUsername = requesterUsername
        )
    }

    companion object {
        private const val ALPHANUMERIC_CHARS =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        private const val DOCUMENT_ID_LENGTH = 20
        private val secureRandom = SecureRandom()

        fun generateRandomId(): String {
            val sb = StringBuilder(DOCUMENT_ID_LENGTH)
            repeat(DOCUMENT_ID_LENGTH) {
                val index = secureRandom.nextInt(ALPHANUMERIC_CHARS.length)
                sb.append(ALPHANUMERIC_CHARS[index])
            }
            return sb.toString()
        }
    }
}
