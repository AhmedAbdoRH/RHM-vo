package com.rhmvo.office.notifications

import java.util.Calendar

/**
 * Quiet hours: no polling and no notifications between 00:00 and 06:00 local time.
 */
object QuietHours {
    private const val QUIET_START_HOUR = 0
    private const val QUIET_END_HOUR = 6

    fun isQuietNow(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = nowMillis
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        return hour >= QUIET_START_HOUR && hour < QUIET_END_HOUR
    }
}
