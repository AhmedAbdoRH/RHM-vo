package com.rhmvo.office.data

import android.content.Context
import android.content.SharedPreferences
import com.rhmvo.office.model.ChatMessageMode
import com.rhmvo.office.util.TimestampUtils

data class AuthTokens(
    val idToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long
)

data class LastSeenCursor(
    val createdAtIso: String?,
    val createdAtMillis: Long,
    val messageId: String?
)

class SessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val devicePrefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(DEVICE_PREFS_NAME, Context.MODE_PRIVATE)

    fun getSavedUsername(): String? =
        prefs.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() }

    fun getTokens(): AuthTokens? {
        val idToken = prefs.getString(KEY_ID_TOKEN, null) ?: return null
        val refreshToken = prefs.getString(KEY_REFRESH_TOKEN, null) ?: ""
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0L)
        if (idToken.isBlank()) return null
        return AuthTokens(
            idToken = idToken,
            refreshToken = refreshToken,
            expiresAtEpochMs = expiresAt
        )
    }

    fun saveSession(username: String, tokens: AuthTokens) {
        prefs.edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_ID_TOKEN, tokens.idToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .putLong(KEY_EXPIRES_AT, tokens.expiresAtEpochMs)
            .apply()
    }

    fun updateTokens(tokens: AuthTokens) {
        prefs.edit()
            .putString(KEY_ID_TOKEN, tokens.idToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .putLong(KEY_EXPIRES_AT, tokens.expiresAtEpochMs)
            .apply()
    }

    fun getRefreshToken(): String? =
        prefs.getString(KEY_REFRESH_TOKEN, null)?.takeIf { it.isNotBlank() }

    fun invalidateIdToken() {
        prefs.edit()
            .remove(KEY_ID_TOKEN)
            .putLong(KEY_EXPIRES_AT, 0L)
            .apply()
    }

    fun isNotificationsServiceEnabled(): Boolean =
        prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)

    fun setNotificationsServiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    }

    fun getLastSeenCursor(): LastSeenCursor = LastSeenCursor(
        createdAtIso = prefs.getString(KEY_LAST_SEEN_ISO, null)?.takeIf { it.isNotBlank() },
        createdAtMillis = prefs.getLong(KEY_LAST_SEEN_MILLIS, 0L),
        messageId = prefs.getString(KEY_LAST_SEEN_MSG_ID, null)?.takeIf { it.isNotBlank() }
    )

    fun updateLastSeenIfNewer(createdAtIso: String, createdAtMillis: Long, messageId: String) {
        val currentMillis = prefs.getLong(KEY_LAST_SEEN_MILLIS, 0L)
        val currentId = prefs.getString(KEY_LAST_SEEN_MSG_ID, null)
        if (createdAtMillis > currentMillis ||
            (createdAtMillis == currentMillis && createdAtMillis > 0L && messageId != currentId)
        ) {
            prefs.edit()
                .putString(KEY_LAST_SEEN_ISO, createdAtIso)
                .putLong(KEY_LAST_SEEN_MILLIS, createdAtMillis)
                .putString(KEY_LAST_SEEN_MSG_ID, messageId)
                .apply()
        }
    }

    fun getLastSeenUpdatedAtIso(): String? =
        prefs.getString(KEY_LAST_SEEN_UPDATED_AT_ISO, null)?.takeIf { it.isNotBlank() }

    fun getLastSeenUpdatedAtMillis(): Long =
        prefs.getLong(KEY_LAST_SEEN_UPDATED_AT_MILLIS, 0L)

    fun setLastSeenUpdatedAt(updatedAtIso: String, updatedAtMillis: Long) {
        prefs.edit()
            .putString(KEY_LAST_SEEN_UPDATED_AT_ISO, updatedAtIso)
            .putLong(KEY_LAST_SEEN_UPDATED_AT_MILLIS, updatedAtMillis)
            .apply()
    }

    fun updateLastSeenUpdatedAtIfNewer(updatedAtIso: String, updatedAtMillis: Long) {
        val currentMillis = prefs.getLong(KEY_LAST_SEEN_UPDATED_AT_MILLIS, 0L)
        if (updatedAtMillis > currentMillis) {
            setLastSeenUpdatedAt(updatedAtIso, updatedAtMillis)
        }
    }

    fun getUpdatedAtCursor(username: String, roomId: String): String? {
        val key = "cursor_updated_at_${username}_$roomId"
        return prefs.getString(key, null)?.takeIf { it.isNotBlank() }
            ?: getLastSeenUpdatedAtIso()
    }

    fun setUpdatedAtCursor(username: String, roomId: String, cursorIso: String) {
        if (cursorIso.isBlank()) return
        val millis = TimestampUtils.parseIsoToMillis(cursorIso)
        val key = "cursor_updated_at_${username}_$roomId"
        prefs.edit()
            .putString(key, cursorIso)
            .putString(KEY_LAST_SEEN_UPDATED_AT_ISO, cursorIso)
            .putLong(KEY_LAST_SEEN_UPDATED_AT_MILLIS, millis)
            .apply()
    }

    fun updateUpdatedAtCursorIfNewer(username: String, roomId: String, cursorIso: String) {
        if (cursorIso.isBlank()) return
        val currentIso = getUpdatedAtCursor(username, roomId)
        if (currentIso == null) {
            setUpdatedAtCursor(username, roomId, cursorIso)
            return
        }
        val currentMillis = TimestampUtils.parseIsoToMillis(currentIso)
        val newMillis = TimestampUtils.parseIsoToMillis(cursorIso)
        if (newMillis > currentMillis || (newMillis == currentMillis && cursorIso > currentIso)) {
            setUpdatedAtCursor(username, roomId, cursorIso)
        }
    }

    fun isProfileSetupDoneFor(username: String): Boolean =
        prefs.getString(KEY_PROFILE_SETUP_USER, null) == username

    fun markProfileSetupDoneFor(username: String) {
        prefs.edit().putString(KEY_PROFILE_SETUP_USER, username).apply()
    }

    fun getChatMode(username: String): String {
        val normalizedUser = username.trim().lowercase()
        if (normalizedUser.isEmpty()) return ChatMessageMode.AI
        val raw = devicePrefs.getString(chatModeKey(normalizedUser), null)
        return ChatMessageMode.normalize(raw)
    }

    fun setChatMode(username: String, mode: String) {
        val normalizedUser = username.trim().lowercase()
        if (normalizedUser.isEmpty()) return
        devicePrefs.edit()
            .putString(chatModeKey(normalizedUser), ChatMessageMode.normalize(mode))
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun chatModeKey(normalizedUsername: String): String =
        "chat_mode_$normalizedUsername"

    private companion object {
        const val PREFS_NAME = "rhmvo_session_prefs"
        const val DEVICE_PREFS_NAME = "rhmvo_user_device_prefs"
        const val KEY_USERNAME = "username"
        const val KEY_ID_TOKEN = "id_token"
        const val KEY_REFRESH_TOKEN = "refresh_token"
        const val KEY_EXPIRES_AT = "expires_at_epoch_ms"
        const val KEY_NOTIFICATIONS_ENABLED = "notifications_service_enabled"
        const val KEY_LAST_SEEN_ISO = "last_seen_created_at_iso"
        const val KEY_LAST_SEEN_MILLIS = "last_seen_created_at_millis"
        const val KEY_LAST_SEEN_MSG_ID = "last_seen_message_id"
        const val KEY_LAST_SEEN_UPDATED_AT_ISO = "last_seen_updated_at_iso"
        const val KEY_LAST_SEEN_UPDATED_AT_MILLIS = "last_seen_updated_at_millis"
        const val KEY_PROFILE_SETUP_USER = "profile_setup_username"
    }
}
