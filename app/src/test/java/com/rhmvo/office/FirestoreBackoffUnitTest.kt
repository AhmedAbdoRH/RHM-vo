package com.rhmvo.office

import com.rhmvo.office.data.FirestoreBackoffTracker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FirestoreBackoffUnitTest {

    @Before
    fun setUp() {
        FirestoreBackoffTracker.resetForTesting(appForeground = true)
    }

    @After
    fun tearDown() {
        FirestoreBackoffTracker.resetForTesting(appForeground = true)
    }

    @Test
    fun `exponential backoff escalates 60s 2m 5m 15m 30m cap and resets on success`() {
        val base = 1_000_000L

        assertEquals(60_000L, FirestoreBackoffTracker.recordQuotaExhausted(base))
        assertEquals(1, FirestoreBackoffTracker.consecutiveFailuresCount())
        assertFalse(FirestoreBackoffTracker.isAutoRetryPaused())

        assertEquals(120_000L, FirestoreBackoffTracker.recordQuotaExhausted(base + 100L))
        assertEquals(2, FirestoreBackoffTracker.consecutiveFailuresCount())
        assertFalse(FirestoreBackoffTracker.isAutoRetryPaused())

        // 3rd failure hits MAX_CONSECUTIVE_AUTO_RETRIES and pauses auto-retry
        assertEquals(300_000L, FirestoreBackoffTracker.recordQuotaExhausted(base + 200L))
        assertEquals(3, FirestoreBackoffTracker.consecutiveFailuresCount())
        assertTrue(FirestoreBackoffTracker.isAutoRetryPaused())

        // Subsequent manual/foreground retries still escalate 15m -> 30m cap
        assertEquals(900_000L, FirestoreBackoffTracker.recordQuotaExhausted(base + 300L))
        assertEquals(1_800_000L, FirestoreBackoffTracker.recordQuotaExhausted(base + 400L))
        assertEquals(1_800_000L, FirestoreBackoffTracker.recordQuotaExhausted(base + 500L))

        // Successful server snapshot resets backoff sequence completely
        FirestoreBackoffTracker.recordSuccess()
        assertEquals(0, FirestoreBackoffTracker.consecutiveFailuresCount())
        assertEquals(0L, FirestoreBackoffTracker.currentCooldownMs())
        assertFalse(FirestoreBackoffTracker.isAutoRetryPaused())
        assertFalse(FirestoreBackoffTracker.isQuotaCoolingDown(base + 600L))
        assertEquals(60_000L, FirestoreBackoffTracker.recordQuotaExhausted(base + 700L))
    }

    @Test
    fun `coalesced quota failures inside active cooldown do not double increment`() {
        val base = 5_000_000L

        assertTrue(FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown(base))
        assertEquals(1, FirestoreBackoffTracker.consecutiveFailuresCount())
        assertTrue(FirestoreBackoffTracker.isQuotaCoolingDown(base + 10_000L))

        // Simultaneous failure during active 60s window is ignored
        assertFalse(FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown(base + 10_000L))
        assertEquals(1, FirestoreBackoffTracker.consecutiveFailuresCount())

        // Once cooldown expires, next failure advances to step 2 (120s)
        assertTrue(FirestoreBackoffTracker.recordQuotaExhaustedIfNotCoolingDown(base + 60_001L))
        assertEquals(2, FirestoreBackoffTracker.consecutiveFailuresCount())
        assertEquals(120_000L, FirestoreBackoffTracker.currentCooldownMs())
    }

    @Test
    fun `background stops auto retry and foreground return resumes with notification`() {
        var foregroundNotified = 0
        FirestoreBackoffTracker.addForegroundListener { foregroundNotified++ }

        FirestoreBackoffTracker.setAppForeground(false)
        assertFalse(FirestoreBackoffTracker.shouldScheduleAutoRetry())

        FirestoreBackoffTracker.recordQuotaExhausted(10_000L)
        FirestoreBackoffTracker.recordQuotaExhausted(20_000L)
        FirestoreBackoffTracker.recordQuotaExhausted(30_000L)
        assertTrue(FirestoreBackoffTracker.isAutoRetryPaused())
        assertFalse(FirestoreBackoffTracker.shouldScheduleAutoRetry())

        // Returning to foreground clears pause and invokes registered listeners
        FirestoreBackoffTracker.setAppForeground(true)
        assertFalse(FirestoreBackoffTracker.isAutoRetryPaused())
        assertTrue(FirestoreBackoffTracker.shouldScheduleAutoRetry())
        assertTrue(foregroundNotified >= 1)
    }

    @Test
    fun `manual retry clears pause and active wait while keeping escalation count`() {
        val base = 2_000_000L
        FirestoreBackoffTracker.recordQuotaExhausted(base)
        FirestoreBackoffTracker.recordQuotaExhausted(base + 100L)
        FirestoreBackoffTracker.recordQuotaExhausted(base + 200L)
        assertTrue(FirestoreBackoffTracker.isAutoRetryPaused())
        assertTrue(FirestoreBackoffTracker.isQuotaCoolingDown(base + 500L))

        FirestoreBackoffTracker.prepareManualRetry()
        assertFalse(FirestoreBackoffTracker.isAutoRetryPaused())
        assertFalse(FirestoreBackoffTracker.isQuotaCoolingDown(base + 500L))
        assertTrue(FirestoreBackoffTracker.shouldScheduleAutoRetry())
        assertEquals(3, FirestoreBackoffTracker.consecutiveFailuresCount())
    }
}
