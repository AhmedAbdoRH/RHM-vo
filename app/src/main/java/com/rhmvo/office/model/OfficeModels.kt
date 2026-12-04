package com.rhmvo.office.model

import androidx.compose.ui.graphics.Color
import com.rhmvo.office.ui.theme.AvatarAbol3zm
import com.rhmvo.office.ui.theme.AvatarAhmed
import com.rhmvo.office.ui.theme.AvatarAssistant

data class OfficeMember(
    val username: String,
    val defaultDisplayName: String,
    val presetDisplayName: String? = null,
    val isOwner: Boolean = false,
    val badgeColor: Color
)

data class UserProfile(
    val username: String,
    val displayName: String,
    val photoBase64: String? = null
)

sealed class DisplayNameValidation {
    data class Valid(val normalized: String) : DisplayNameValidation()
    data object Empty : DisplayNameValidation()
    data object TooLong : DisplayNameValidation()
}

object OfficeDirectory {
    const val GROUP_ROOM_ID = "group"
    const val GROUP_ROOM_TITLE = "غرفة المكتب العامة"
    const val MAX_DISPLAY_NAME_LENGTH = 30
    const val AHMED_USERNAME = "ahmed"
    const val ASSISTANT_USERNAME = "assistant"

    val members: List<OfficeMember> = listOf(
        OfficeMember(
            username = "ahmed",
            defaultDisplayName = "أحمد عبده",
            presetDisplayName = null,
            isOwner = true,
            badgeColor = AvatarAhmed
        ),
        OfficeMember(
            username = "abol3zm",
            defaultDisplayName = "أحمد أبو العزم",
            presetDisplayName = null,
            isOwner = false,
            badgeColor = AvatarAbol3zm
        ),
        OfficeMember(
            username = "assistant",
            defaultDisplayName = "Bo7sen Ai",
            presetDisplayName = "Bo7sen Ai",
            isOwner = false,
            badgeColor = AvatarAssistant
        )
    )

    private val membersByUsername: Map<String, OfficeMember> =
        members.associateBy { it.username }

    fun isAllowedUsername(username: String): Boolean =
        membersByUsername.containsKey(username)

    fun findMember(username: String): OfficeMember? =
        membersByUsername[username]

    fun canEditDisplayName(username: String): Boolean =
        membersByUsername[username]?.presetDisplayName == null

    fun canEditAssistantPhoto(username: String?): Boolean =
        username == AHMED_USERNAME

    fun canControlAutomations(username: String?): Boolean =
        username == AHMED_USERNAME

    fun resolveDisplayName(username: String, profileDisplayName: String? = null): String {
        val member = membersByUsername[username]
        if (member?.presetDisplayName != null) {
            return member.presetDisplayName
        }
        val trimmed = profileDisplayName?.trim()
        if (!trimmed.isNullOrEmpty()) {
            return trimmed
        }
        return member?.defaultDisplayName ?: username
    }

    fun displayNameFor(username: String): String =
        resolveDisplayName(username, null)

    fun defaultMentionFallbackName(username: String): String = when (username) {
        "ahmed" -> "Ahmed"
        "abol3zm" -> "Abol3zm"
        "assistant" -> "Bo7sen Ai"
        else -> resolveDisplayName(username, null)
    }

    fun mentionDisplayName(
        username: String,
        profiles: Map<String, UserProfile> = emptyMap()
    ): String {
        val member = membersByUsername[username]
        if (member?.presetDisplayName != null) {
            return member.presetDisplayName
        }
        val profileName = profiles[username]?.displayName?.trim()
        if (!profileName.isNullOrEmpty()) {
            return profileName
        }
        return defaultMentionFallbackName(username)
    }

    fun validateCustomDisplayName(rawInput: String): DisplayNameValidation {
        val trimmed = rawInput.trim()
        return when {
            trimmed.isEmpty() -> DisplayNameValidation.Empty
            trimmed.length > MAX_DISPLAY_NAME_LENGTH -> DisplayNameValidation.TooLong
            else -> DisplayNameValidation.Valid(trimmed)
        }
    }
}

enum class ReactionType(val key: String, val emoji: String) {
    LIKE(key = "like", emoji = "👍"),
    YELLOW_HEART(key = "yellow_heart", emoji = "💛"),
    LAUGH(key = "laugh", emoji = "😂");

    companion object {
        fun fromKey(key: String?): ReactionType? =
            entries.firstOrNull { it.key == key }
    }
}

object ChatMessageMode {
    const val AI = "ai"
    const val DIRECT = "direct"

    fun normalize(raw: String?): String =
        when (raw?.trim()?.lowercase()) {
            DIRECT -> DIRECT
            else -> AI
        }

    fun toggled(current: String?): String =
        if (normalize(current) == AI) DIRECT else AI
}

data class ChatMessage(
    val id: String,
    val roomId: String,
    val sender: String,
    val text: String,
    val mentions: List<String> = emptyList(),
    val replyToId: String? = null,
    val replyToSender: String? = null,
    val replyToPreview: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val hasImage: Boolean = false,
    val hasAudio: Boolean = false,
    val imageBase64: String? = null,
    val audioBase64: String? = null,
    val audioDurationSec: Int? = null,
    val createdAtIso: String,
    val createdAtMillis: Long,
    val updatedAtIso: String = createdAtIso,
    val updatedAtMillis: Long = createdAtMillis,
    val mode: String = ChatMessageMode.AI,
    // optional track name written by the office employee, used for the persona name and avatar in the group chat
    val track: String? = null,
    // sent (default); sending and confirmed are optimistic local copies until the snapshot returns the real doc
    val sendState: String = "sent"
)
