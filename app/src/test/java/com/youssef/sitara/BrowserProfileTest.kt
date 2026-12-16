package com.youssef.sitara

import com.youssef.sitara.ui.browser.BrowserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the browsing tab tells the site it is, and how it lays the page out. */
class BrowserProfileTest {

    private val mobile = "Mozilla/5.0 (Linux; Android 13; SM-A135F) Mobile Safari/537.36"

    @Test
    fun `desktop asks for a desktop identity`() {
        val ua = BrowserProfile.userAgent(desktop = true, mobileUserAgent = mobile)
        assertTrue(ua.contains("X11"))
        assertTrue(ua.contains("Chrome/"))
        assertFalse(ua.contains("Mobile"))
        assertFalse(ua.contains("Android"))
    }

    @Test
    fun `mobile keeps the device identity`() {
        assertEquals(mobile, BrowserProfile.userAgent(desktop = false, mobileUserAgent = mobile))
    }

    @Test
    fun `desktop sets a wide viewport and overview mode`() {
        val profile = BrowserProfile.viewport(desktop = true)
        assertTrue(profile.wideViewport)
        assertTrue(profile.overviewMode)
        assertTrue(profile.supportZoom)
        assertTrue(profile.builtInZoom)
    }

    @Test
    fun `mobile does not force a wide viewport but still zooms`() {
        val profile = BrowserProfile.viewport(desktop = false)
        assertFalse(profile.wideViewport)
        assertFalse(profile.overviewMode)
        assertTrue(profile.supportZoom)
    }
}
