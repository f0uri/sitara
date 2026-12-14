package com.youssef.sitara

import com.youssef.sitara.util.Version
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun patchBumpIsNewer() {
        assertTrue(Version.isNewer("1.0.1", "1.0.0"))
        assertTrue(Version.isNewer("1.1.0", "1.0.9"))
        assertTrue(Version.isNewer("2.0", "1.9.9"))
    }

    @Test
    fun sameVersionIsNotNewer() {
        assertFalse(Version.isNewer("1.0.0", "1.0.0"))
        assertFalse(Version.isNewer("1.0", "1.0.0"))
    }

    @Test
    fun olderVersionIsNotNewer() {
        assertFalse(Version.isNewer("0.9.9", "1.0.0"))
    }

    @Test
    fun nonsenseTagIsNotAnUpdate() {
        assertFalse(Version.isNewer("nightly", "1.0.0"))
        assertFalse(Version.isNewer("", "1.0.0"))
    }
}
