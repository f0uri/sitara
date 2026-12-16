package com.youssef.sitara.ui.browser

/** What the browsing tab asks the site for, and how the page is laid out on the screen. */
data class ViewportConfig(
    val desktop: Boolean,
    val wideViewport: Boolean,
    val overviewMode: Boolean,
    val supportZoom: Boolean,
    val builtInZoom: Boolean,
)

/**
 * The two profiles the browsing tab can wear. Desktop is the default: the site's own desktop
 * layout, scaled to fit the phone, with pinch to zoom for the small text. Mobile is there for the
 * pages that misbehave when laid out wide.
 */
object BrowserProfile {

    /** A desktop Chrome identity. No app, no platform and no source name in it. */
    const val DESKTOP_UA =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/120.0.0.0 Safari/537.36"

    fun userAgent(desktop: Boolean, mobileUserAgent: String): String =
        if (desktop) DESKTOP_UA else mobileUserAgent

    fun viewport(desktop: Boolean): ViewportConfig = ViewportConfig(
        desktop = desktop,
        wideViewport = desktop,
        overviewMode = desktop,
        // Pinch works in both, so the small text at desktop width is always readable.
        supportZoom = true,
        builtInZoom = true,
    )
}
