package com.youssef.sitara.data.store

import android.content.Context
import com.youssef.sitara.util.LocaleHelper

/**
 * Everything the app remembers about how it should behave. All of it is a preference, none
 * of it is a record of what he watched.
 */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The 18+ confirmation. Nothing renders before this is true. */
    var gateAccepted: Boolean
        get() = prefs.getBoolean(KEY_GATE, false)
        set(value) = prefs.edit().putBoolean(KEY_GATE, value).apply()

    /** "system", "light" or "dark". */
    var theme: String
        get() = prefs.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    /**
     * Discreet mode, on by default: the window refuses screenshots and the recent-apps
     * thumbnail shows the app's background instead of what is on screen.
     */
    var discreetMode: Boolean
        get() = prefs.getBoolean(KEY_DISCREET, true)
        set(value) = prefs.edit().putBoolean(KEY_DISCREET, value).apply()

    /** When true the launcher shows the neutral label instead of ستارة. */
    var neutralLabel: Boolean
        get() = prefs.getBoolean(KEY_NEUTRAL_LABEL, false)
        set(value) = prefs.edit().putBoolean(KEY_NEUTRAL_LABEL, value).apply()

    /**
     * Play in the phone's browser instead of inside the app. Remembered on purpose: it is the
     * fallback for devices whose WebView cannot show the picture, and having to choose it on
     * every play would be its own bug.
     */
    var openInBrowser: Boolean
        get() = prefs.getBoolean(KEY_OPEN_IN_BROWSER, false)
        set(value) = prefs.edit().putBoolean(KEY_OPEN_IN_BROWSER, value).apply()

    /** Preview clips on the cards. On by default; the next switch decides where they may run. */
    var previewEnabled: Boolean
        get() = prefs.getBoolean(KEY_PREVIEW, true)
        set(value) = prefs.edit().putBoolean(KEY_PREVIEW, value).apply()

    /** Wi-Fi only unless he says otherwise: a preview is a video he did not ask to play. */
    var previewOnWifiOnly: Boolean
        get() = prefs.getBoolean(KEY_PREVIEW_WIFI_ONLY, true)
        set(value) = prefs.edit().putBoolean(KEY_PREVIEW_WIFI_ONLY, value).apply()

    /**
     * The next page each endless list asks for. Persisted so an open continues where the last one
     * stopped instead of restarting at page one and showing the same videos again.
     */
    var homeNextPage: Int
        get() = prefs.getInt(KEY_HOME_PAGE, 1).coerceAtLeast(1)
        set(value) = prefs.edit().putInt(KEY_HOME_PAGE, value.coerceAtLeast(1)).apply()

    var arabNextPage: Int
        get() = prefs.getInt(KEY_ARAB_PAGE, 1).coerceAtLeast(1)
        set(value) = prefs.edit().putInt(KEY_ARAB_PAGE, value.coerceAtLeast(1)).apply()

    var hentaiNextPage: Int
        get() = prefs.getInt(KEY_HENTAI_PAGE, 1).coerceAtLeast(1)
        set(value) = prefs.edit().putInt(KEY_HENTAI_PAGE, value.coerceAtLeast(1)).apply()

    var relatedNextPage: Int
        get() = prefs.getInt(KEY_RELATED_PAGE, 2).coerceAtLeast(1)
        set(value) = prefs.edit().putInt(KEY_RELATED_PAGE, value.coerceAtLeast(1)).apply()

    /**
     * The browsing tab forgets everything when he leaves it, except for a site he explicitly asked
     * to remember. Off by default, one host at a time.
     */
    fun siteCookiesAllowed(host: String): Boolean =
        prefs.getStringSet(KEY_COOKIE_HOSTS, emptySet())?.contains(host.lowercase()) == true

    fun allowSiteCookies(host: String, allowed: Boolean) {
        val current = prefs.getStringSet(KEY_COOKIE_HOSTS, emptySet())?.toMutableSet() ?: mutableSetOf()
        if (allowed) current.add(host.lowercase()) else current.remove(host.lowercase())
        prefs.edit().putStringSet(KEY_COOKIE_HOSTS, current).apply()
    }

    /** The browsing tab asks for the site's desktop layout unless he turns it off. */
    var desktopSites: Boolean
        get() = prefs.getBoolean(KEY_DESKTOP_SITES, true)
        set(value) = prefs.edit().putBoolean(KEY_DESKTOP_SITES, value).apply()

    /** A page cursor per list and per source, so no page is ever asked for twice. */
    fun pageCursor(key: String): Int =
        prefs.getInt("page_" + key, 1).coerceAtLeast(1)

    fun setPageCursor(key: String, page: Int) {
        prefs.edit().putInt("page_" + key, page.coerceAtLeast(1)).apply()
    }

    var language: String
        get() = prefs.getString(LocaleHelper.KEY_LANGUAGE, LocaleHelper.DEFAULT_LANGUAGE)
            ?: LocaleHelper.DEFAULT_LANGUAGE
        set(value) = prefs.edit().putString(LocaleHelper.KEY_LANGUAGE, value).apply()

    var lastUpdateCheck: Long
        get() = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, value).apply()

    var lastUpdateSeen: String?
        get() = prefs.getString(KEY_LAST_UPDATE_SEEN, null)
        set(value) = prefs.edit().putString(KEY_LAST_UPDATE_SEEN, value).apply()

    companion object {
        const val PREFS = "sitara_settings"

        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        private const val KEY_GATE = "gate_accepted"
        private const val KEY_THEME = "theme"
        private const val KEY_DISCREET = "discreet_mode"
        private const val KEY_NEUTRAL_LABEL = "neutral_label"
        private const val KEY_OPEN_IN_BROWSER = "open_in_browser"
        private const val KEY_DESKTOP_SITES = "desktop_sites"
        private const val KEY_COOKIE_HOSTS = "cookie_hosts"
        private const val KEY_HOME_PAGE = "home_next_page"
        private const val KEY_ARAB_PAGE = "arab_next_page"
        private const val KEY_HENTAI_PAGE = "hentai_next_page"
        private const val KEY_RELATED_PAGE = "related_next_page"
        private const val KEY_PREVIEW = "card_preview"
        private const val KEY_PREVIEW_WIFI_ONLY = "card_preview_wifi_only"
        private const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        private const val KEY_LAST_UPDATE_SEEN = "last_update_seen"
    }
}
