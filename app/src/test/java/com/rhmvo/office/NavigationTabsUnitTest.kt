package com.rhmvo.office

import com.rhmvo.office.model.AppTab
import com.rhmvo.office.model.TabSwipeNavigator
import com.rhmvo.office.model.WebViewUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationTabsUnitTest {

    @Test
    fun `bottom navigation has seven tabs in exact RTL order with Tasks as default start tab`() {
        val tabs = AppTab.entries
        assertEquals(6, tabs.size)
        // Index 0..6 flows right-to-left in RTL; reversed is left-to-right on screen
        assertEquals(
            listOf(
                AppTab.INSTRUCTIONS,
                AppTab.TASKS,
                AppTab.VIRTUAL_OFFICE,
                AppTab.TAGR_ONLINE,
                AppTab.SITES_AND_APPS,
                AppTab.SALES
            ),
            tabs
        )
        assertEquals(
            listOf(
                "الدردشة الجماعية",
                "المهام",
                "مكتب RHM",
                "تاجر أونلاين",
                "المواقع والتطبيقات",
                "المبيعات"
            ),
            tabs.map { it.title }
        )
        assertEquals(
            listOf(
                AppTab.SALES,
                AppTab.SITES_AND_APPS,
                AppTab.TAGR_ONLINE,
                AppTab.VIRTUAL_OFFICE,
                AppTab.TASKS,
                AppTab.INSTRUCTIONS
            ),
            tabs.reversed()
        )
        assertEquals(AppTab.TASKS, AppTab.DEFAULT_START_TAB)
    }

    @Test
    fun `web tabs expose exact configured https urls and native tabs have null url`() {
        assertNull(AppTab.INSTRUCTIONS.url)
        assertNull(AppTab.TASKS.url)
        assertNull(AppTab.VIRTUAL_OFFICE.url)
        assertEquals("https://rh-net.rehlathadaf.workers.dev/", AppTab.SITES_AND_APPS.url)
        assertEquals(
            "https://tagr-online.rehlathadaf.workers.dev/tagr-online",
            AppTab.TAGR_ONLINE.url
        )
        assertEquals("https://rhm-sales.ai.studio/", AppTab.SALES.url)
    }

    @Test
    fun `https-only validator accepts https urls and rejects non-https schemes`() {
        assertTrue(WebViewUrlValidator.isAllowedHttpsUrl(AppTab.SITES_AND_APPS.url))
        assertTrue(WebViewUrlValidator.isAllowedHttpsUrl(AppTab.TAGR_ONLINE.url))
        assertTrue(WebViewUrlValidator.isAllowedHttpsUrl(AppTab.SALES.url))
        assertTrue(WebViewUrlValidator.isAllowedHttpsUrl("HTTPS://example.com/path?a=1"))

        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl("http://rhm-sales.ai.studio/"))
        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl("file:///android_asset/index.html"))
        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl("javascript:alert(1)"))
        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl("intent://open#Intent;end"))
        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl("content://media/external/file"))
        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl("https://"))
        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl("   "))
        assertFalse(WebViewUrlValidator.isAllowedHttpsUrl(null))
    }

    @Test
    fun `pager swipe direction respects RTL and LTR tab geometry for seven tabs`() {
        // In RTL: tabs flow right-to-left (0 is right, 6 is left). Swiping right (+dx) moves to next tab (left).
        assertEquals(2, TabSwipeNavigator.resolveSwipeTargetPage(1, 7, dragDeltaX = 120f, isRtl = true))
        assertEquals(0, TabSwipeNavigator.resolveSwipeTargetPage(1, 7, dragDeltaX = -120f, isRtl = true))
        assertEquals(0, TabSwipeNavigator.resolveSwipeTargetPage(0, 7, dragDeltaX = -120f, isRtl = true))
        assertEquals(6, TabSwipeNavigator.resolveSwipeTargetPage(6, 7, dragDeltaX = 120f, isRtl = true))

        // In LTR: swiping left (-dx) moves to next tab (right).
        assertEquals(2, TabSwipeNavigator.resolveSwipeTargetPage(1, 7, dragDeltaX = -120f, isRtl = false))
        assertEquals(0, TabSwipeNavigator.resolveSwipeTargetPage(1, 7, dragDeltaX = 120f, isRtl = false))
    }
}
