package com.rhmvo.office

import com.rhmvo.office.model.AutomationHelper
import com.rhmvo.office.model.AutomationItem
import com.rhmvo.office.model.AutomationStatus
import com.rhmvo.office.model.OfficeDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class AutomationUnitTest {

    @Test
    fun `parseFromMap parses complete automation document with all required and optional fields`() {
        val lastRun = Date(1_733_000_000_000L)
        val nextRun = Date(1_733_086_400_000L)
        val updated = Date(1_733_050_000_000L)

        val parsed = AutomationHelper.parseFromMap(
            id = "auto_daily_report",
            data = mapOf(
                "title" to "  تقرير المبيعات اليومي  ",
                "description" to "تجميع مبيعات اليوم وإرسال ملخص للفريق",
                "schedule" to "يوميا 9 ص",
                "method" to "استعلام قاعدة المبيعات ثم النشر في الدردشة",
                "status" to "running",
                "enabled" to true,
                "progress" to 68.7,
                "lastRunAt" to lastRun,
                "nextRunAt" to nextRun,
                "lastResult" to "تم إرسال تقرير أمس بنجاح",
                "updatedAt" to updated
            )
        )

        assertNotNull(parsed)
        parsed!!
        assertEquals("auto_daily_report", parsed.id)
        assertEquals("تقرير المبيعات اليومي", parsed.title)
        assertEquals("تجميع مبيعات اليوم وإرسال ملخص للفريق", parsed.description)
        assertEquals("يوميا 9 ص", parsed.schedule)
        assertEquals("استعلام قاعدة المبيعات ثم النشر في الدردشة", parsed.method)
        assertEquals(AutomationStatus.RUNNING, parsed.status)
        assertTrue(parsed.enabled)
        assertEquals(68, parsed.progress)
        assertEquals(lastRun.time, parsed.lastRunAtMillis)
        assertEquals(nextRun.time, parsed.nextRunAtMillis)
        assertEquals("تم إرسال تقرير أمس بنجاح", parsed.lastResult)
        assertEquals(updated.time, parsed.updatedAtMillis)
    }

    @Test
    fun `parseFromMap handles missing optional fields clamps progress and infers status fallback`() {
        val parsed = AutomationHelper.parseFromMap(
            id = "auto_2",
            data = mapOf(
                "title" to "مراقبة الطلبات",
                "schedule" to "كل ساعة",
                "method" to "فحص الطلبات الجديدة",
                "status" to "unknown_value",
                "enabled" to false,
                "progress" to 145,
                "lastRunAt" to null,
                "nextRunAt" to null,
                "lastResult" to "   ",
                "updatedAt" to "2026-12-01T10:00:00.000Z"
            )
        )

        assertNotNull(parsed)
        parsed!!
        assertEquals(AutomationStatus.PAUSED, parsed.status)
        assertFalse(parsed.enabled)
        assertEquals(100, parsed.progress)
        assertNull(parsed.lastRunAtMillis)
        assertNull(parsed.nextRunAtMillis)
        assertNull(parsed.lastResult)
        assertTrue(parsed.updatedAtMillis > 0L)

        val negativeProgress = AutomationHelper.parseFromMap(
            id = "auto_3",
            data = mapOf(
                "title" to "مزامنة",
                "status" to "FAILED",
                "enabled" to true,
                "progress" to -20
            )
        )
        assertNotNull(negativeProgress)
        assertEquals(AutomationStatus.FAILED, negativeProgress!!.status)
        assertEquals(0, negativeProgress.progress)
        assertEquals(0L, negativeProgress.updatedAtMillis)
    }

    @Test
    fun `parseFromMap returns null for empty documents or blank id`() {
        assertNull(AutomationHelper.parseFromMap(id = "", data = mapOf("title" to "test")))
        assertNull(AutomationHelper.parseFromMap(id = "doc_1", data = emptyMap()))
        assertNull(
            AutomationHelper.parseFromMap(
                id = "doc_2",
                data = mapOf("title" to "   ", "description" to "", "method" to "")
            )
        )
    }

    @Test
    fun `sortAutomations orders by updatedAt desc and summarize counts active vs paused`() {
        val items = listOf(
            AutomationItem(id = "a1", title = "قديم", status = AutomationStatus.ACTIVE, enabled = true, updatedAtMillis = 100L),
            AutomationItem(id = "a2", title = "جديد", status = AutomationStatus.RUNNING, enabled = true, updatedAtMillis = 500L),
            AutomationItem(id = "a3", title = "متوقف", status = AutomationStatus.PAUSED, enabled = false, updatedAtMillis = 300L),
            AutomationItem(id = "a4", title = "مكتمل", status = AutomationStatus.DONE, enabled = true, updatedAtMillis = 400L),
            AutomationItem(id = "a5", title = "فشل", status = AutomationStatus.FAILED, enabled = true, updatedAtMillis = 200L)
        )

        val sorted = AutomationHelper.sortAutomations(items)
        assertEquals(listOf("a2", "a4", "a3", "a5", "a1"), sorted.map { it.id })

        val summary = AutomationHelper.summarize(sorted)
        assertEquals(2, summary.activeCount) // ACTIVE + RUNNING
        assertEquals(1, summary.pausedCount) // PAUSED
    }

    @Test
    fun `only ahmed can control automations and toggle payload contains only enabled status and updatedAt`() {
        assertTrue(OfficeDirectory.canControlAutomations("ahmed"))
        assertFalse(OfficeDirectory.canControlAutomations("abol3zm"))
        assertFalse(OfficeDirectory.canControlAutomations("assistant"))
        assertFalse(OfficeDirectory.canControlAutomations(null))

        val activeItem = AutomationItem(
            id = "auto_1",
            title = "اختبار",
            status = AutomationStatus.ACTIVE,
            enabled = true
        )
        val pauseNextEnabled = AutomationHelper.nextToggleEnabled(activeItem)
        assertFalse(pauseNextEnabled)

        val pausePayload = AutomationHelper.buildToggleUpdatePayload(pauseNextEnabled, "SERVER_TS")
        assertEquals(setOf("enabled", "status", "updatedAt"), pausePayload.keys)
        assertEquals(false, pausePayload["enabled"])
        assertEquals("paused", pausePayload["status"])
        assertEquals("SERVER_TS", pausePayload["updatedAt"])

        val pausedItem = activeItem.copy(status = AutomationStatus.PAUSED, enabled = false)
        val resumeNextEnabled = AutomationHelper.nextToggleEnabled(pausedItem)
        assertTrue(resumeNextEnabled)

        val resumePayload = AutomationHelper.buildToggleUpdatePayload(resumeNextEnabled, "SERVER_TS")
        assertEquals(setOf("enabled", "status", "updatedAt"), resumePayload.keys)
        assertEquals(true, resumePayload["enabled"])
        assertEquals("active", resumePayload["status"])
        assertEquals("SERVER_TS", resumePayload["updatedAt"])
    }
}
