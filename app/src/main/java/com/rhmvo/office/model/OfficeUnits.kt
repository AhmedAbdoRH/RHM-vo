package com.rhmvo.office.model

/**
 * The office is two halves. A unit is a first-class thing: it owns its tasks, its automations
 * and its employees, and it decides which Slack channel its work is reported in.
 *
 * Routing is decided by the task's unit, never by parsing the task title.
 */
data class OfficeUnit(
    val id: String,
    val name: String,
    val slackChannelId: String,
    val order: Long = 0L
)

object OfficeUnitHelper {
    const val FIELD_UNIT_ID = "unitId"
    const val FIELD_UNIT_CHANNEL = "unitChannel"
    const val UNITS_DOC_ID = "_units"

    const val UNIT_PROGRAMMING = "programming"
    const val UNIT_MARKETING = "marketing"

    const val CHANNEL_PROGRAMMING = "C0CQP3GH2QJ"
    const val CHANNEL_MARKETING = "C0CQM0LA44W"

    val defaultUnits: List<OfficeUnit> = listOf(
        OfficeUnit(
            id = UNIT_PROGRAMMING,
            name = "البرمجة وتاجر اونلاين",
            slackChannelId = CHANNEL_PROGRAMMING,
            order = 1L
        ),
        OfficeUnit(
            id = UNIT_MARKETING,
            name = "التسويق والمبيعات",
            slackChannelId = CHANNEL_MARKETING,
            order = 2L
        )
    )

    fun unitById(id: String?): OfficeUnit? =
        defaultUnits.firstOrNull { it.id == id?.trim() }

    fun channelFor(unitId: String?): String =
        unitById(unitId)?.slackChannelId ?: CHANNEL_PROGRAMMING

    /**
     * The unit of a task: the stored unit wins; otherwise the task's path decides, and a path
     * that is not recognisably marketing belongs to programming.
     */
    fun resolveUnitId(explicitUnitId: String?, trackName: String?): String {
        val explicit = explicitUnitId?.trim()?.takeIf { it.isNotEmpty() }
        if (explicit != null && unitById(explicit) != null) return explicit
        val name = trackName?.trim().orEmpty()
        val isMarketing = name.contains("تسويق") ||
            name.contains("مبيعات") ||
            name.contains("ماركتنج") ||
            name.contains("marketing", ignoreCase = true)
        return if (isMarketing) UNIT_MARKETING else UNIT_PROGRAMMING
    }
}
