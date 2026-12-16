package com.youssef.sitara

import com.youssef.sitara.data.store.SiteStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The rules behind the site list: what a typed address becomes, and what a label defaults to. */
class SiteStoreRulesTest {

    @Test
    fun `a bare host gets a scheme`() {
        assertEquals("https://example.org", SiteStore.normalise("example.org"))
        assertEquals("https://example.org/path", SiteStore.normalise("example.org/path"))
    }

    @Test
    fun `an address with a scheme is kept as typed`() {
        assertEquals("http://example.org/a", SiteStore.normalise("http://example.org/a"))
        assertEquals("https://example.org/a", SiteStore.normalise("  https://example.org/a  "))
    }

    @Test
    fun `something that is not an address is refused`() {
        assertNull(SiteStore.normalise(""))
        assertNull(SiteStore.normalise("   "))
        assertNull(SiteStore.normalise("not a url"))
    }

    @Test
    fun `the default label is the host, without www`() {
        assertEquals("example.org", SiteStore.hostOf("https://www.example.org/tags/arab"))
        assertEquals("example.org", SiteStore.hostOf("https://example.org"))
    }
}
