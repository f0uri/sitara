package com.youssef.sitara.data.tube

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** How a quality menu is applied: by track inside one stream, or by loading another master. */
enum class QualityMode {
    /** One master with several variants: the player switches tracks and keeps its position. */
    TRACK,

    /** One master per quality (Pornhub): the player reloads the chosen master at the same spot. */
    SOURCE,

    /** A single quality: no menu worth showing. */
    SINGLE,
}

/**
 * A playable stream, resolved just now.
 *
 * Nothing about it is stored: the page is read again on the next play, because every one of
 * these addresses is signed and expires.
 */
data class ResolvedStream(
    val site: TubeSite,
    val pageUrl: String,
    val masterUrl: String,
    val qualities: List<PageQuality>,
    val variants: List<Variant>,
    val headers: Map<String, String>,
) {
    val mode: QualityMode
        get() = when {
            variants.size > 1 -> QualityMode.TRACK
            qualities.size > 1 -> QualityMode.SOURCE
            else -> QualityMode.SINGLE
        }

    val best: Variant? get() = MasterPlaylist.best(variants)
}

class StreamResolveException(val pageUrl: String, message: String) : IOException(message)

/**
 * Reads a tube page and hands back the master playlist it serves.
 *
 * A plain mobile client is enough: the pages carry the stream address in their own JSON for
 * every visitor, so no cookies, no sign-in and no web player are involved. The page's own
 * address is sent as the Referer, which is what the CDNs expect for the playlist that follows.
 */
class StreamResolver(private val client: OkHttpClient) {

    suspend fun resolve(pageUrl: String): ResolvedStream {
        val site = TubeSite.forUrl(pageUrl)
            ?: throw StreamResolveException(pageUrl, "not a supported site")
        val html = get(pageUrl, referer = site.baseUrl)
        val qualities = PageExtractors.masters(site, html)
        val master = qualities.firstOrNull()
            ?: throw StreamResolveException(pageUrl, "no stream in the page")
        val variants = runCatching { variants(master.url, referer = pageUrl) }.getOrDefault(emptyList())
        return ResolvedStream(
            site = site,
            pageUrl = pageUrl,
            masterUrl = master.url,
            qualities = qualities,
            variants = variants,
            headers = headers(pageUrl),
        )
    }

    /** The variants inside one master playlist. */
    suspend fun variants(masterUrl: String, referer: String?): List<Variant> =
        MasterPlaylist.parse(get(masterUrl, referer = referer), masterUrl)

    /** Search one site, for the page an item came from. */
    suspend fun search(site: TubeSite, query: String): List<TubeItem> =
        PageExtractors.items(site, get(site.search(query), referer = site.baseUrl))

    /** A site's listing, one page of it. */
    suspend fun listing(site: TubeSite, url: String = site.hentaiUrl, page: Int = 1): List<TubeItem> =
        PageExtractors.items(site, get(site.paged(url, page), referer = site.baseUrl))

    private fun headers(referer: String?): Map<String, String> = buildMap {
        put("User-Agent", USER_AGENT)
        put("Accept-Language", "en-US,en;q=0.9")
        if (referer != null) put("Referer", referer)
    }

    private suspend fun get(url: String, referer: String?): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .apply { if (referer != null) header("Referer", referer) }
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw StreamResolveException(url, "HTTP ${response.code}")
            }
            response.body?.string().orEmpty()
        }
    }

    companion object {
        /**
         * A current mobile Chrome. The pages answer the same HTML to it as to a desktop client,
         * and the player needs the same header when it fetches the playlist and its segments.
         */
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; TECNO KJ5) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/131.0.0.0 Mobile Safari/537.36"
    }
}
