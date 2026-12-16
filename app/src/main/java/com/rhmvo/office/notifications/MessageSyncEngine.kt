package com.rhmvo.office.notifications

import android.content.Context
import com.rhmvo.office.data.FirebaseRestClient
import com.rhmvo.office.data.FirestoreRepository
import com.rhmvo.office.data.ProfileCache
import com.rhmvo.office.data.SessionStore
import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.OfficeDirectory
import com.rhmvo.office.util.ChatSyncHelper
import com.rhmvo.office.util.MentionParser
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object AppVisibilityTracker {
    @Volatile
    var isChatForeground: Boolean = false
}

object MessageSyncEngine {
    private val syncMutex = Mutex()

    suspend fun checkForNewMessagesAndNotify(context: Context): Boolean = syncMutex.withLock {
        val appContext = context.applicationContext
        val sessionStore = SessionStore(appContext)
        val username = sessionStore.getSavedUsername() ?: return false
        if (!OfficeDirectory.isAllowedUsername(username)) return false
        if (QuietHours.isQuietNow()) return false

        val restClient = FirebaseRestClient(sessionStore)
        val repository = FirestoreRepository(restClient)
        ProfileCache.ensureLoaded(repository, username)
        val roomId = OfficeDirectory.GROUP_ROOM_ID

        val cursor = sessionStore.getUpdatedAtCursor(username, roomId)
        if (cursor.isNullOrBlank()) {
            val initialMessages = repository.fetchBootstrapMessages(roomId, username)
            seedCursorFromMessages(sessionStore, initialMessages, username, roomId)
            return true
        }

        val updatedMessages = repository.fetchIncrementalMessages(
            roomId = roomId,
            username = username,
            cursorIso = cursor
        )

        if (updatedMessages.isNotEmpty()) {
            val greatestUpdatedAt = ChatSyncHelper.findGreatestUpdatedAt(updatedMessages)
            if (!greatestUpdatedAt.isNullOrBlank()) {
                sessionStore.updateUpdatedAtCursorIfNewer(username, roomId, greatestUpdatedAt)
            }
            for (msg in updatedMessages) {
                if (msg.sender != username && !AppVisibilityTracker.isChatForeground) {
                    NotificationHelper.showGroupMessageNotification(
                        context = appContext,
                        message = msg,
                        isMention = MentionParser.isUserMentioned(msg, username)
                    )
                }
            }
        }
        return true
    }

    fun seedCursorFromMessages(
        sessionStore: SessionStore,
        messages: List<ChatMessage>,
        username: String = sessionStore.getSavedUsername().orEmpty(),
        roomId: String = OfficeDirectory.GROUP_ROOM_ID
    ) {
        val greatest = ChatSyncHelper.findGreatestUpdatedAt(messages)
        if (!greatest.isNullOrBlank() && username.isNotBlank()) {
            sessionStore.setUpdatedAtCursor(username, roomId, greatest)
        }
    }
}
