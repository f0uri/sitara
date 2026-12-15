package com.youssef.sitara.data.tube

import java.net.URI
import java.net.URLEncoder

/**
 * The three tube sites the native player can resolve a stream from.
 *
 * Nothing here is cached or stored: a page address, a search address and the host rule are the
 * whole of what the app knows about a site. The stream address itself is asked for on every play.
 */
enum class TubeSite(
    val id: String,
    val host: String,
    val displayName: String,
    /** The hentai listing used by the feed's hentai tab. */
    val hentaiUrl: String,
    /** The Arabic listing used by the feed's Arabic tab. */
    val arabUrl: String,
) {
    XVIDEOS(
        "xvideos", "xvideos.com", "XVideos",
        "https://www.xvideos.com/tags/hentai",
        "https://www.xvideos.com/tags/arab",
    ),
    XNXX(
        "xnxx", "xnxx.com", "XNXX",
        "https://www.xnxx.com/search/hentai",
        "https://www.xnxx.com/search/arab",
    ),
    PORNHUB(
        "pornhub", "pornhub.com", "Pornhub",
        "https://www.pornhub.com/video/search?search=hentai",
        "https://www.pornhub.com/video/search?search=arab",
    );

    val baseUrl: String get() = "https://www.$host"

    /** True when this site owns [url], including its cdn and m. subdomains. */
    fun owns(url: String): Boolean {
        val name = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return name == host || name.endsWith(".$host")
    }

    /** A site search for one title, used to find the page an item came from. */
    fun search(query: String): String {
        val text = query.trim()
        val encoded = URLEncoder.encode(text, "UTF-8").replace("+", "%20")
        return when (this) {
            XVIDEOS -> "$baseUrl/?k=$encoded"
            XNXX -> "$baseUrl/search/$encoded"
            PORNHUB -> "$baseUrl/video/search?search=$encoded"
        }
    }

    /** The same listing, one page further in: `/2` on the two path sites, `&page=2` on Pornhub. */
    fun paged(url: String, page: Int): String {
        if (page <= 1) return url
        return if (url.contains('?')) "$url&page=$page" else "$url/$page"
    }

    fun absolute(pathOrUrl: String): String = when {
        pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://") -> pathOrUrl
        pathOrUrl.startsWith("/") -> baseUrl + pathOrUrl
        else -> baseUrl + "/" + pathOrUrl
    }

    companion object {
        fun forUrl(url: String): TubeSite? = entries.firstOrNull { it.owns(url) }

        /** True for a page that is one video, on any of the sites. */
        fun isVideoPage(url: String): Boolean {
            val site = forUrl(url) ?: return false
            val path = runCatching { java.net.URI(url).path ?: "" }.getOrDefault("")
            return when (site) {
                XVIDEOS -> path.startsWith("/video.") || path.startsWith("/video-")
                XNXX -> path.startsWith("/video-")
                PORNHUB -> url.contains("view_video.php") || path.startsWith("/view_video")
            }
        }
    }
}
