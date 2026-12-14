package com.youssef.sitara.data.tube

/** One quality the page itself offers, before its master playlist is read. */
data class PageQuality(val height: Int, val url: String)

/** One row of a tube listing or search page. */
data class TubeItem(
    val site: TubeSite,
    val pageUrl: String,
    val title: String,
    val thumbnail: String?,
    val durationSeconds: Int,
)

/**
 * Everything read out of a tube page, as pure functions of its HTML.
 *
 * The three sites put the same facts in different places, so each has its own reader, but none
 * of them touches the network or an Android type: the whole of the parsing is decided here and
 * covered by tests, which is the only proof this can offer without a device.
 */
object PageExtractors {

    /** `https:\/\/host\/a.m3u8?x` appears in page JSON; the escaped slashes are undone first. */
    private val ESCAPED_SLASH = Regex("""\\/""")
    private val M3U8 = Regex("""https?://[^\s"'<>\\]+?\.m3u8[^\s"'<>\\]*""")
    private val HLS_OBJECT = Regex("""\{[^{}]*master\.m3u8[^{}]*\}""")
    private val PH_QUALITY = Regex(""""quality"\s*:\s*"?(\d{3,4})"?""")
    private val PH_URL = Regex(""""videoUrl"\s*:\s*"(https?://[^"]+)"""")

    fun plain(html: String): String = ESCAPED_SLASH.replace(html, "/")

    /**
     * The master playlists a page offers, highest quality first. Pornhub lists one master per
     * quality in its `mediaDefinitions`; the other two serve a single master that carries the
     * variants itself.
     */
    fun masters(site: TubeSite, html: String): List<PageQuality> {
        val text = plain(html)
        if (site == TubeSite.PORNHUB) {
            val found = HLS_OBJECT.findAll(text).mapNotNull { match ->
                val block = match.value
                val height = PH_QUALITY.find(block)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                val url = PH_URL.find(block)?.groupValues?.get(1) ?: return@mapNotNull null
                if (height > 0) PageQuality(height, url) else null
            }.distinctBy { it.url }.toList()
            if (found.isNotEmpty()) return found.sortedByDescending { it.height }
        }
        val single = M3U8.find(text)?.value ?: return emptyList()
        return listOf(PageQuality(0, single))
    }

    /** The best master a page offers, or null when it offers none. */
    fun bestMaster(site: TubeSite, html: String): String? = masters(site, html).firstOrNull()?.url

    /** Listing and search rows: page address, title, thumbnail and runtime. */
    fun items(site: TubeSite, html: String): List<TubeItem> = when (site) {
        TubeSite.XVIDEOS -> blocks(html, "<div id=\"video_").mapNotNull { block ->
            val path = Regex("""href="(/video\.[^"]+)"""").find(block)?.groupValues?.get(1)
                ?: return@mapNotNull null
            val title = Regex("""title="([^"]+)"""").find(block)?.groupValues?.get(1).orEmpty()
            if (title.isBlank()) return@mapNotNull null
            TubeItem(
                site = site,
                pageUrl = site.absolute(path),
                title = title,
                thumbnail = thumbnail(block),
                durationSeconds = duration(
                    Regex("""class="duration">([^<]*)</span>""").find(block)?.groupValues?.get(1)
                ),
            )
        }
        TubeSite.XNXX -> blocks(html, "<div id=\"video_").mapNotNull { block ->
            val path = Regex("""href="(/video-[^"]+)"""").find(block)?.groupValues?.get(1)
                ?: return@mapNotNull null
            val stated = Regex("""title="([^"]{6,})"""").find(block)?.groupValues?.get(1)
            TubeItem(
                site = site,
                pageUrl = site.absolute(path),
                title = stated?.takeIf { it.isNotBlank() } ?: slugTitle(path),
                thumbnail = thumbnail(block),
                durationSeconds = duration(
                    Regex("""class="duration">([^<]*)<""").find(block)?.groupValues?.get(1)
                        ?: Regex("""class="right">([^<]*)<""").find(block)?.groupValues?.get(1)
                        ?: Regex("""class="metadata">([^<]+)<""").find(block)?.groupValues?.get(1)
                ),
            )
        }
        TubeSite.PORNHUB -> blocks(html, "<div class=\"positionRelative singleVideo\">").mapNotNull { block ->
            val key = Regex("""viewkey=([a-z0-9]+)""").find(block)?.groupValues?.get(1)
                ?: return@mapNotNull null
            val title = Regex("""alt="([^"]+)"""").find(block)?.groupValues?.get(1).orEmpty()
            if (title.isBlank()) return@mapNotNull null
            TubeItem(
                site = site,
                pageUrl = "${site.baseUrl}/view_video.php?viewkey=$key",
                title = title,
                thumbnail = Regex("""src="(https://[^"]+)"""").find(block)?.groupValues?.get(1),
                durationSeconds = duration(
                    Regex("""class="time">([^<]+)<""").find(block)?.groupValues?.get(1)
                ),
            )
        }
    }

    /** `17 min`, `27:09`, `1:02:03` and `12m 4s` all become seconds; anything else is 0. */
    fun duration(text: String?): Int {
        val value = text?.trim().orEmpty()
        if (value.isEmpty()) return 0
        Regex("""(\d+):(\d{2}):(\d{2})""").find(value)?.let {
            return it.groupValues[1].toInt() * 3600 + it.groupValues[2].toInt() * 60 + it.groupValues[3].toInt()
        }
        Regex("""(\d+):(\d{2})""").find(value)?.let {
            return it.groupValues[1].toInt() * 60 + it.groupValues[2].toInt()
        }
        Regex("""(\d+)\s*min""", RegexOption.IGNORE_CASE).find(value)?.let {
            return it.groupValues[1].toInt() * 60
        }
        return 0
    }

    private fun blocks(html: String, marker: String): List<String> =
        html.split(marker).drop(1)

    private fun thumbnail(block: String): String? =
        Regex("""data-src="([^"]+)"""").find(block)?.groupValues?.get(1)
            ?: Regex("""src="(https://[^"]+)"""").find(block)?.groupValues?.get(1)

    /** `/video-1efu0nd7/some_title_here.` becomes `some title here`. */
    private fun slugTitle(path: String): String =
        path.substringAfterLast('/')
            .trimEnd('.')
            .replace('_', ' ')
            .trim()
}
