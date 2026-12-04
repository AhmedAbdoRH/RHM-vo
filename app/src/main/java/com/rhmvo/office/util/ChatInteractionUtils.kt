package com.rhmvo.office.util

import com.rhmvo.office.model.ChatMessage
import com.rhmvo.office.model.ReactionType

data class ReactionChipSummary(
    val type: ReactionType,
    val count: Int,
    val isSelectedByMe: Boolean
)

object ChatInteractionHelper {
    const val MAX_REPLY_PREVIEW_CHARS = 100

    fun formatReplyPreview(
        message: ChatMessage,
        photoFallbackLabel: String,
        voiceFallbackFormat: (String) -> String
    ): String {
        val rawText = message.text
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()

        val rawPreview = when {
            rawText.isNotEmpty() -> rawText
            !message.imageBase64.isNullOrBlank() -> photoFallbackLabel
            !message.audioBase64.isNullOrBlank() ->
                voiceFallbackFormat(MediaLimits.formatDurationSeconds(message.audioDurationSec ?: 0))
            else -> ""
        }
        return truncatePreview(rawPreview)
    }

    fun truncatePreview(raw: String, maxLength: Int = MAX_REPLY_PREVIEW_CHARS): String {
        val normalized = raw.trim()
        if (normalized.length <= maxLength) return normalized
        if (maxLength <= 1) return normalized.take(maxLength)
        return normalized.take(maxLength - 1).trimEnd() + "…"
    }

    fun computeNextReactionKey(
        currentReactions: Map<String, String>,
        username: String,
        selectedType: ReactionType
    ): String? {
        return if (currentReactions[username] == selectedType.key) {
            null
        } else {
            selectedType.key
        }
    }

    fun applyReactionChange(
        currentReactions: Map<String, String>,
        username: String,
        nextReactionKey: String?
    ): Map<String, String> {
        val updated = currentReactions.toMutableMap()
        if (nextReactionKey == null) {
            updated.remove(username)
        } else {
            updated[username] = nextReactionKey
        }
        return updated
    }

    fun aggregateReactions(
        reactions: Map<String, String>,
        currentUsername: String
    ): List<ReactionChipSummary> {
        if (reactions.isEmpty()) return emptyList()
        val myReaction = reactions[currentUsername]
        return ReactionType.entries.mapNotNull { type ->
            val count = reactions.values.count { it == type.key }
            if (count > 0) {
                ReactionChipSummary(
                    type = type,
                    count = count,
                    isSelectedByMe = myReaction == type.key
                )
            } else {
                null
            }
        }
    }
}
