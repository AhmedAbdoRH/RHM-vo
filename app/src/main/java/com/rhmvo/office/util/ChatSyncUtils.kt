package com.rhmvo.office.util

import com.rhmvo.office.model.ChatMessage

object ChatSyncHelper {
    const val BATCH_LIMIT = 20
    const val MAX_DRAIN_ROUNDS = 5

    val PROJECTION_FIELDS = listOf(
        "roomId",
        "sender",
        "text",
        "mentions",
        "replyToId",
        "replyToSender",
        "replyToPreview",
        "reactions",
        "hasImage",
        "hasAudio",
        "audioDurationSec",
        "createdAt",
        "updatedAt",
        "mode"
    )

    fun findGreatestUpdatedAt(messages: List<ChatMessage>): String? {
        if (messages.isEmpty()) return null
        return messages.maxWithOrNull(
            compareBy<ChatMessage> { it.updatedAtMillis }
                .thenBy { it.updatedAtIso }
                .thenBy { it.createdAtMillis }
                .thenBy { it.id }
        )?.let { msg ->
            if (msg.updatedAtIso.isNotBlank()) msg.updatedAtIso else msg.createdAtIso
        }?.takeIf { it.isNotBlank() }
    }

    fun mergeMessages(
        existingList: List<ChatMessage>,
        incomingBatch: List<ChatMessage>
    ): List<ChatMessage> {
        if (incomingBatch.isEmpty()) return existingList
        val map = LinkedHashMap<String, ChatMessage>(existingList.size + incomingBatch.size)
        for (msg in existingList) {
            map[msg.id] = msg
        }
        for (incoming in incomingBatch) {
            val existing = map[incoming.id]
            if (existing != null) {
                // Deduplicate & Update: update reactions/text/flags while preserving media loaded in memory
                map[incoming.id] = incoming.copy(
                    imageBase64 = incoming.imageBase64 ?: existing.imageBase64,
                    audioBase64 = incoming.audioBase64 ?: existing.audioBase64,
                    audioDurationSec = incoming.audioDurationSec ?: existing.audioDurationSec,
                    hasImage = incoming.hasImage || existing.hasImage || !existing.imageBase64.isNullOrBlank(),
                    hasAudio = incoming.hasAudio || existing.hasAudio || !existing.audioBase64.isNullOrBlank()
                )
            } else {
                map[incoming.id] = incoming
            }
        }
        return map.values.sortedWith(compareBy<ChatMessage> { it.createdAtMillis }.thenBy { it.id })
    }

    fun buildSelectProjectionJson(): String {
        val fieldsJson = PROJECTION_FIELDS.joinToString(",") { """{"fieldPath":"$it"}""" }
        return """{"fields":[$fieldsJson]}"""
    }

    fun buildBootstrapQueryJson(
        roomId: String,
        orderByField: String = "updatedAt",
        limit: Int = BATCH_LIMIT
    ): String {
        return """{"structuredQuery":{"from":[{"collectionId":"messages"}],"where":{"fieldFilter":{"field":{"fieldPath":"roomId"},"op":"EQUAL","value":{"stringValue":"$roomId"}}},"orderBy":[{"field":{"fieldPath":"$orderByField"},"direction":"DESCENDING"}],"limit":$limit}}"""
    }

    fun buildIncrementalQueryJson(
        roomId: String,
        cursorIso: String,
        limit: Int = BATCH_LIMIT
    ): String {
        val select = buildSelectProjectionJson()
        return """{"structuredQuery":{"select":$select,"from":[{"collectionId":"messages"}],"where":{"compositeFilter":{"op":"AND","filters":[{"fieldFilter":{"field":{"fieldPath":"roomId"},"op":"EQUAL","value":{"stringValue":"$roomId"}}},{"fieldFilter":{"field":{"fieldPath":"updatedAt"},"op":"GREATER_THAN","value":{"timestampValue":"$cursorIso"}}}]}},"orderBy":[{"field":{"fieldPath":"updatedAt"},"direction":"ASCENDING"}],"limit":$limit}}"""
    }

    fun buildSingleFieldIncrementalQueryJson(
        cursorIso: String,
        limit: Int = BATCH_LIMIT
    ): String {
        val select = buildSelectProjectionJson()
        return """{"structuredQuery":{"select":$select,"from":[{"collectionId":"messages"}],"where":{"fieldFilter":{"field":{"fieldPath":"updatedAt"},"op":"GREATER_THAN","value":{"timestampValue":"$cursorIso"}}},"orderBy":[{"field":{"fieldPath":"updatedAt"},"direction":"ASCENDING"}],"limit":$limit}}"""
    }
}
