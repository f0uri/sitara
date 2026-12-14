package com.youssef.sitara.util

/**
 * The one host a top-level navigation may land on inside the player WebView.
 *
 * The provider's player page is on adultembed.com; the iframes inside it (the signing hop and
 * the streaming host) are not top-level navigations and are deliberately not restricted here.
 * Anything that tries to replace the player with a page off this host is refused, so an ad
 * cannot walk the app off the player.
 */
object PlayerUrls {

    const val PROVIDER_HOST = "adultembed.com"

    fun isProviderHost(host: String?): Boolean {
        val name = host?.lowercase() ?: return false
        return name == PROVIDER_HOST || name.endsWith(".$PROVIDER_HOST")
    }
}
