package com.rhmvo.office.model

import com.rhmvo.office.util.TimestampUtils
import java.util.Date

enum class AutomationStatus(val key: String) {
    ACTIVE("active"),
    PAUSED("paused"),
    RUNNING("running"),
    DONE("done"),
    FAILED("failed");

    companion object {
        fun fromRaw(raw: String?, enabled: Boolean): AutomationStatus {
            val normalized = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.key == normalized }
                ?: if (enabled) ACTIVE else PAUSED
        }
    }
}

data class AutomationItem(
    val id: String,
    val title: String,
    val description: String = "",
    val schedule: String = "",
    val method: String = "",
    val ownerTrackId: String? = null,
    val status: AutomationStatus = AutomationStatus.ACTIVE,
    val enabled: Boolean = true,
    val progress: Int = 0,
    val lastRunAtMillis: Long? = null,
    val nextRunAtMillis: Long? = null,
    val lastResult: String? = null,
    val updatedAtMillis: Long = 0L
)

data class AutomationSummary(
    val activeCount: Int,
    val pausedCount: Int
)

object AutomationHelper {
    const val COLLECTION_AUTOMATIONS = "automations"
    const val FIELD_TITLE = "title"
    const val FIELD_DESCRIPTION = "description"
    const val FIELD_SCHEDULE = "schedule"
    const val FIELD_METHOD = "method"
    const val FIELD_OWNER_TRACK = "ownerTrackId"
    const val FIELD_STATUS = "status"
    const val FIELD_ENABLED = "enabled"
    const val FIELD_PROGRESS = "progress"
    const val FIELD_LAST_RUN_AT = "lastRunAt"
    const val FIELD_NEXT_RUN_AT = "nextRunAt"
    const val FIELD_LAST_RESULT = "lastResult"
    const val FIELD_UPDATED_AT = "updatedAt"

    fun sortAutomations(items: List<AutomationItem>): List<AutomationItem> {
        return items.sortedWith(
            compareByDescending<AutomationItem> { it.updatedAtMillis }
                .thenBy { it.title }
                .thenBy { it.id }
        )
    }

    fun summarize(items: List<AutomationItem>): AutomationSummary {
        val active = items.count {
            it.status == AutomationStatus.ACTIVE || it.status == AutomationStatus.RUNNING
        }
        val paused = items.count { it.status == AutomationStatus.PAUSED }
        return AutomationSummary(activeCount = active, pausedCount = paused)
    }

    fun isPausedForToggle(item: AutomationItem): Boolean {
        return !item.enabled || item.status == AutomationStatus.PAUSED
    }

    fun nextToggleEnabled(item: AutomationItem): Boolean {
        return isPausedForToggle(item)
    }

    fun buildToggleUpdatePayload(nextEnabled: Boolean, updatedAtValue: Any): Map<String, Any> {
        val nextStatus = if (nextEnabled) {
            AutomationStatus.ACTIVE.key
        } else {
            AutomationStatus.PAUSED.key
        }
        return hashMapOf(
            FIELD_ENABLED to nextEnabled,
            FIELD_STATUS to nextStatus,
            FIELD_UPDATED_AT to updatedAtValue
        )
    }

    fun parseFromMap(
        id: String,
        data: Map<String, Any?>,
        timestampExtractor: (Any?) -> Long? = ::defaultTimestampMillisExtractor
    ): AutomationItem? {
        if (id.isBlank()) return null

        val rawTitle = (data[FIELD_TITLE] as? String)?.trim().orEmpty()
        val description = (data[FIELD_DESCRIPTION] as? String)?.trim().orEmpty()
        val schedule = (data[FIELD_SCHEDULE] as? String)?.trim().orEmpty()
        val method = (data[FIELD_METHOD] as? String)?.trim().orEmpty()
        val ownerTrackId = (data[FIELD_OWNER_TRACK] as? String)?.trim()?.takeIf { it.isNotEmpty() }

        if (rawTitle.isEmpty() && description.isEmpty() && method.isEmpty()) {
            return null
        }

        val title = rawTitle.ifEmpty { description.ifEmpty { id } }
        val rawStatus = data[FIELD_STATUS] as? String
        val enabled = when (val rawEnabled = data[FIELD_ENABLED]) {
            is Boolean -> rawEnabled
            is Number -> rawEnabled.toInt() != 0
            is String -> rawEnabled.trim().equals("true", ignoreCase = true)
            else -> rawStatus?.trim()?.lowercase() != AutomationStatus.PAUSED.key
        }
        val status = AutomationStatus.fromRaw(rawStatus, enabled)
        val rawProgress = (data[FIELD_PROGRESS] as? Number)?.toDouble()
            ?: (data[FIELD_PROGRESS] as? String)?.trim()?.toDoubleOrNull()
            ?: 0.0
        val progress = rawProgress.toInt().coerceIn(0, 100)

        val lastRunAtMillis = timestampExtractor(data[FIELD_LAST_RUN_AT])?.takeIf { it > 0L }
        val nextRunAtMillis = timestampExtractor(data[FIELD_NEXT_RUN_AT])?.takeIf { it > 0L }
        val updatedAtMillis = timestampExtractor(data[FIELD_UPDATED_AT])?.takeIf { it > 0L } ?: 0L
        val lastResult = (data[FIELD_LAST_RESULT] as? String)?.trim()?.takeIf { it.isNotEmpty() }

        return AutomationItem(
            id = id,
            title = title,
            description = description,
            schedule = schedule,
            method = method,
            ownerTrackId = ownerTrackId,
            status = status,
            enabled = enabled,
            progress = progress,
            lastRunAtMillis = lastRunAtMillis,
            nextRunAtMillis = nextRunAtMillis,
            lastResult = lastResult,
            updatedAtMillis = updatedAtMillis
        )
    }

    fun defaultTimestampMillisExtractor(raw: Any?): Long? {
        return when (raw) {
            null -> null
            is Long -> raw
            is Number -> raw.toLong()
            is Date -> raw.time
            is String -> TimestampUtils.parseIsoToMillis(raw).takeIf { it > 0L }
            else -> null
        }
    }
}
