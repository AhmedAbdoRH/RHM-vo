package com.rhmvo.office.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TimestampUtils {
    private val isoRegex =
        Regex("""^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.(\d+))?(?:Z|\+00:00)$""")

    fun parseIsoToMillis(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        val match = isoRegex.matchEntire(iso.trim())
        if (match != null) {
            val basePart = match.groupValues[1]
            val fractionPart = match.groupValues[2]
            val millisPart = if (fractionPart.isEmpty()) {
                0L
            } else {
                fractionPart.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            }
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }
            val baseDate = runCatching { parser.parse(basePart) }.getOrNull()
            if (baseDate != null) {
                return baseDate.time + millisPart
            }
        }
        return 0L
    }

    fun formatLocalTime(millis: Long): String {
        if (millis <= 0L) return ""
        val formatter = SimpleDateFormat("h:mm a", Locale("ar"))
        return formatter.format(Date(millis))
    }

    fun dayKey(millis: Long): Long {
        if (millis <= 0L) return -1L
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val year = cal.get(Calendar.YEAR).toLong()
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR).toLong()
        return year * 1000L + dayOfYear
    }

    fun formatArabicDayLabel(
        millis: Long,
        todayLabel: String,
        yesterdayLabel: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (millis <= 0L) return ""
        val targetCal = Calendar.getInstance().apply { timeInMillis = millis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val targetYear = targetCal.get(Calendar.YEAR)
        val targetDay = targetCal.get(Calendar.DAY_OF_YEAR)
        val nowYear = nowCal.get(Calendar.YEAR)
        val nowDay = nowCal.get(Calendar.DAY_OF_YEAR)

        if (targetYear == nowYear && targetDay == nowDay) {
            return todayLabel
        }

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (targetYear == yesterdayCal.get(Calendar.YEAR) &&
            targetDay == yesterdayCal.get(Calendar.DAY_OF_YEAR)
        ) {
            return yesterdayLabel
        }

        val pattern = if (targetYear == nowYear) "d MMMM" else "d MMMM yyyy"
        return SimpleDateFormat(pattern, Locale("ar")).format(Date(millis))
    }

    fun nowIso(): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(Date())
    }

    fun formatMillisToIso(millis: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(Date(millis))
    }

    fun formatArabicDateTime(
        millis: Long?,
        todayLabel: String,
        yesterdayLabel: String,
        tomorrowLabel: String,
        nowMillis: Long = System.currentTimeMillis()
    ): String? {
        if (millis == null || millis <= 0L) return null
        val targetCal = Calendar.getInstance().apply { timeInMillis = millis }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        val targetYear = targetCal.get(Calendar.YEAR)
        val targetDay = targetCal.get(Calendar.DAY_OF_YEAR)
        val nowYear = nowCal.get(Calendar.YEAR)
        val nowDay = nowCal.get(Calendar.DAY_OF_YEAR)

        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val tomorrowCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val dayLabel = when {
            targetYear == nowYear && targetDay == nowDay -> todayLabel
            targetYear == yesterdayCal.get(Calendar.YEAR) &&
                targetDay == yesterdayCal.get(Calendar.DAY_OF_YEAR) -> yesterdayLabel
            targetYear == tomorrowCal.get(Calendar.YEAR) &&
                targetDay == tomorrowCal.get(Calendar.DAY_OF_YEAR) -> tomorrowLabel
            targetYear == nowYear -> SimpleDateFormat("d MMMM", Locale("ar")).format(Date(millis))
            else -> SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(Date(millis))
        }
        val timeLabel = formatLocalTime(millis)
        return "$dayLabel • $timeLabel"
    }
}
