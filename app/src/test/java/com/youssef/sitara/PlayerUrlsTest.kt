package com.youssef.sitara

import com.youssef.sitara.util.PlayerUrls
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The WebView lets the player's own frames load from anywhere, but a top-level navigation may
 * only land on the provider. These are the cases that rule has to get right.
 */
class PlayerUrlsTest {

    @Test
    fun providerAndItsSubdomainsAreAllowed() {
        assertTrue(PlayerUrls.isProviderHost("adultembed.com"))
        assertTrue(PlayerUrls.isProviderHost("www.adultembed.com"))
        assertTrue(PlayerUrls.isProviderHost("ADULTEMBED.COM"))
    }

    @Test
    fun otherHostsAreRefused() {
        assertFalse(PlayerUrls.isProviderHost("playmogo.com"))
        assertFalse(PlayerUrls.isProviderHost("example.test"))
        assertFalse(PlayerUrls.isProviderHost(null))
    }

    @Test
    fun lookalikeDomainsAreRefused() {
        assertFalse(PlayerUrls.isProviderHost("adultembed.com.evil.test"))
        assertFalse(PlayerUrls.isProviderHost("notadultembed.com"))
        assertFalse(PlayerUrls.isProviderHost("adultembed.co"))
    }
}
