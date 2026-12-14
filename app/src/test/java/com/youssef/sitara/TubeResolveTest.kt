package com.youssef.sitara

import com.youssef.sitara.data.tube.MasterPlaylist
import com.youssef.sitara.data.tube.MatchConfidence
import com.youssef.sitara.data.tube.PageExtractors
import com.youssef.sitara.data.tube.QualityMode
import com.youssef.sitara.data.tube.ResolvedStream
import com.youssef.sitara.data.tube.TitleMatch
import com.youssef.sitara.data.tube.TubeItem
import com.youssef.sitara.data.tube.TubeSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The resolver's rules, pinned. Every fixture below is the shape of a real page, trimmed:
 * the escaped-slash JSON the two XV-style sites print, Pornhub's mediaDefinitions objects, and
 * one listing block per site.
 */
class TubeResolveTest {

    // ---- master playlists -------------------------------------------------------------------

    private val xvMaster = """
        #EXTM3U
        #EXT-X-STREAM-INF:PROGRAM-ID=1,BANDWIDTH=815104,RESOLUTION=854x480,NAME="480p"
        hls-480p-a8148.m3u8
        #EXT-X-STREAM-INF:PROGRAM-ID=1,BANDWIDTH=3375104,RESOLUTION=1920x1080,NAME="1080p"
        hls-1080p-307ef.m3u8
        #EXT-X-STREAM-INF:PROGRAM-ID=1,BANDWIDTH=475136,RESOLUTION=640x360,NAME="360p"
        hls-360p-b0f0a.m3u8
    """.trimIndent()

    private val phMaster = """
        #EXTM3U
        #EXT-X-STREAM-INF:PROGRAM-ID=1,BANDWIDTH=2777028,RESOLUTION=1920x1080,FRAME-RATE=25.000,CODECS="avc1.640028,mp4a.40.2"
        index-v1-a1.m3u8?hdnea=st=1~exp=2~hmac=abc
    """.trimIndent()

    @Test
    fun `master playlist keeps every variant and resolves relative uris`() {
        val base = "https://hls-cdn77.xvideos-cdn.com/abc==,1797278678/uuid/8/hls.m3u8"
        val variants = MasterPlaylist.parse(xvMaster, base)
        assertEquals(3, variants.size)
        assertTrue(variants.all { it.url.startsWith("https://hls-cdn77.xvideos-cdn.com/abc==,1797278678/uuid/8/hls-") })
        assertEquals("https://hls-cdn77.xvideos-cdn.com/abc==,1797278678/uuid/8/hls-1080p-307ef.m3u8", variants[1].url)
    }

    @Test
    fun `highest resolution is first and labels come from the playlist`() {
        val variants = MasterPlaylist.parse(xvMaster, "https://cdn.example/x/hls.m3u8")
        val sorted = MasterPlaylist.sorted(variants)
        assertEquals(listOf("1080p", "480p", "360p"), sorted.map { it.label })
        assertEquals(1080, MasterPlaylist.best(variants)?.height)
        assertEquals(3375104L, MasterPlaylist.best(variants)?.bandwidth)
    }

    @Test
    fun `quoted codecs with a comma do not split the attributes`() {
        val variants = MasterPlaylist.parse(phMaster, "https://km-h.phncdn.com/x/master.m3u8?hdnea=1")
        assertEquals(1, variants.size)
        assertEquals(1080, variants[0].height)
        assertEquals(2777028L, variants[0].bandwidth)
        assertEquals("1080p", variants[0].label)
    }

    @Test
    fun `a playlist without resolution falls back to its name then its bandwidth`() {
        val text = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=900000,NAME=\"high\"\na.m3u8\n"
        assertEquals("high", MasterPlaylist.parse(text, "https://x/y.m3u8")[0].label)
        val bare = "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=900000\nb.m3u8\n"
        assertEquals("900 kbps", MasterPlaylist.parse(bare, "https://x/y.m3u8")[0].label)
    }

    // ---- page extraction --------------------------------------------------------------------

    private val xvPage = """
        <script>
        html5player = new HTML5Player('html5video', '92853070', {"categories":"virtual_reality",
        "hls":"https:\/\/hls-cdn77.xvideos-cdn.com\/FQ0wZ_629VHbjUDLmGjIow==,1797278678\/ea974fe7\/8\/hls.m3u8",
        "video_url_high":"https:\/\/cdn.xvideos.com\/v.mp4"});
        </script>
    """.trimIndent()

    private val phPage = """
        <script>var flashvars_72068955 = {"mediaDefinitions":[
        {"format":"hls","videoUrl":"https:\/\/km-h.phncdn.com\/hls\/1080P_4000K_1.mp4\/master.m3u8?hdnea=1","quality":"1080","defaultQuality":false},
        {"format":"hls","videoUrl":"https:\/\/km-h.phncdn.com\/hls\/240P_1000K_1.mp4\/master.m3u8?hdnea=2","quality":"240","defaultQuality":false},
        {"format":"hls","videoUrl":"https:\/\/km-h.phncdn.com\/hls\/720P_4000K_1.mp4\/master.m3u8?hdnea=3","quality":"720","defaultQuality":false}
        ],"video_title":"x"};</script>
    """.trimIndent()

    @Test
    fun `xvideos and xnxx pages yield one master with its escaped slashes undone`() {
        val master = PageExtractors.bestMaster(TubeSite.XVIDEOS, xvPage)
        assertEquals(
            "https://hls-cdn77.xvideos-cdn.com/FQ0wZ_629VHbjUDLmGjIow==,1797278678/ea974fe7/8/hls.m3u8",
            master,
        )
        assertEquals(master, PageExtractors.bestMaster(TubeSite.XNXX, xvPage))
    }

    @Test
    fun `pornhub page yields one master per quality, highest first`() {
        val qualities = PageExtractors.masters(TubeSite.PORNHUB, phPage)
        assertEquals(listOf(1080, 720, 240), qualities.map { it.height })
        assertTrue(qualities[0].url.startsWith("https://km-h.phcdn.com".replace("phcdn", "phncdn")))
        assertTrue(qualities[0].url.endsWith("master.m3u8?hdnea=1"))
    }

    @Test
    fun `a page without a stream yields nothing rather than a wrong address`() {
        assertNull(PageExtractors.bestMaster(TubeSite.XVIDEOS, "<html>nothing here</html>"))
        assertTrue(PageExtractors.masters(TubeSite.PORNHUB, "<html></html>").isEmpty())
    }

    private val xvListing = """
        <div id="video_olldkue998c" data-id="1" class="thumb-block "><div class="thumb-inside">
        <div class="thumb"><a href="/video.olldkue998c/60733456/0/pure_taboo_title"><img
        data-src="https://thumb-cdn77.xvideos-cdn.com/a/xn_1_t.jpg" src="blank.gif"></a>
        <span class="duration">17 min</span></div>
        <p class="title"><a href="/video.olldkue998c/60733456/0/pure_taboo_title" title="PURE TABOO Codi Vore">PURE TABOO</a></p>
        </div></div>
    """.trimIndent()

    private val xnxxListing = """
        <div id="video_1efu0nd7" data-id="84719543" class="thumb-block "><div class="thumb-inside">
        <div class="thumb"><a href="/video-1efu0nd7/threesom_and_beautiful_hentai."><img
        data-src="https://thumb-cdn77.xnxx-cdn.com/b/xn_1_t.jpg" src="blank.gif"></a></div>
        <p class="metadata"><span class="right">12 min</span></p>
        </div></div>
    """.trimIndent()

    private val phListing = """
        <div class="positionRelative singleVideo"> <a class="imageLink" href="/view_video.php?viewkey=6acc2eafcc3d3"
        data-poster="https://pix-cdn77.phncdn.com/c6531/poster.jpg"> <img class="videoThumb"
        src="https://pix-cdn77.phncdn.com/c6531/videos/original.mp4/plain/x.jpg"
        alt="Big Tits Argentine Amateur Hotwife"> </a> <div class="duration thumbOverlay">
        <span class="time">27:09</span> </div> </div>
    """.trimIndent()

    @Test
    fun `each listing yields the page address, the title, the thumbnail and the runtime`() {
        val xv = PageExtractors.items(TubeSite.XVIDEOS, xvListing).single()
        assertEquals("https://www.xvideos.com/video.olldkue998c/60733456/0/pure_taboo_title", xv.pageUrl)
        assertEquals("PURE TABOO Codi Vore", xv.title)
        assertEquals(17 * 60, xv.durationSeconds)
        assertTrue(xv.thumbnail!!.endsWith("xn_1_t.jpg"))

        val xn = PageExtractors.items(TubeSite.XNXX, xnxxListing).single()
        assertEquals("https://www.xnxx.com/video-1efu0nd7/threesom_and_beautiful_hentai.", xn.pageUrl)
        assertEquals("threesom and beautiful hentai", xn.title)
        assertEquals(12 * 60, xn.durationSeconds)

        val ph = PageExtractors.items(TubeSite.PORNHUB, phListing).single()
        assertEquals("https://www.pornhub.com/view_video.php?viewkey=6acc2eafcc3d3", ph.pageUrl)
        assertEquals("Big Tits Argentine Amateur Hotwife", ph.title)
        assertEquals(27 * 60 + 9, ph.durationSeconds)
    }

    @Test
    fun `runtimes in every shape the sites use`() {
        assertEquals(1020, PageExtractors.duration("17 min"))
        assertEquals(1629, PageExtractors.duration("27:09"))
        assertEquals(3723, PageExtractors.duration("1:02:03"))
        assertEquals(0, PageExtractors.duration(null))
        assertEquals(0, PageExtractors.duration("HD"))
    }

    // ---- the match guard --------------------------------------------------------------------

    private fun item(title: String, seconds: Int) =
        TubeItem(TubeSite.XVIDEOS, "https://www.xvideos.com/video.x/1/a", title, null, seconds)

    @Test
    fun `an exact normalised title matches`() {
        val confidence = TitleMatch.confidence(
            catalogueTitle = "Pure Taboo: Codi Vore!",
            performers = emptyList(),
            durationSeconds = 1020.0,
            candidate = item("PURE TABOO — Codi Vore", 1020),
        )
        assertEquals(MatchConfidence.EXACT_TITLE, confidence)
    }

    @Test
    fun `a performer cannot rescue a result whose runtime disagrees`() {
        val confidence = TitleMatch.confidence(
            catalogueTitle = "Uncomfortable Report",
            performers = listOf("Codi Vore"),
            durationSeconds = 900.0,
            candidate = item("Uncomfortable Report Codi Vore", 1000),
        )
        assertEquals(MatchConfidence.NONE, confidence)
    }

    @Test
    fun `a result that only shares the title and names nobody is refused`() {
        val confidence = TitleMatch.confidence(
            catalogueTitle = "Uncomfortable Report",
            performers = listOf("Codi Vore"),
            durationSeconds = 900.0,
            candidate = item("Uncomfortable Report Extended Cut", 900),
        )
        assertEquals(MatchConfidence.NONE, confidence)
    }

    @Test
    fun `title and performer with a matching runtime qualifies`() {
        // How a site usually prints it: the title, a dash, the performer.
        val confidence = TitleMatch.confidence(
            catalogueTitle = "Uncomfortable Report",
            performers = listOf("Codi Vore"),
            durationSeconds = 900.0,
            candidate = item("Uncomfortable Report - Codi Vore", 902),
        )
        assertEquals(MatchConfidence.TITLE_AND_PERFORMER, confidence)

        // The bare title, with the performer only in the catalogue, is the plain exact case.
        assertEquals(
            MatchConfidence.EXACT_TITLE,
            TitleMatch.confidence("Uncomfortable Report", listOf("Codi Vore"), 900.0, item("Uncomfortable Report", 902)),
        )
    }

    @Test
    fun `a different runtime refuses the match even when the title is identical`() {
        assertEquals(
            MatchConfidence.NONE,
            TitleMatch.confidence("Same Title", listOf("Someone"), 600.0, item("Same Title", 640)),
        )
    }

    @Test
    fun `a different title never matches`() {
        assertEquals(
            MatchConfidence.NONE,
            TitleMatch.confidence("One Video", emptyList(), 0.0, item("Another Video", 600)),
        )
    }

    @Test
    fun `best picks a qualifying row and ignores the rest`() {
        val rows = listOf(item("Another", 600), item("Same Title", 0), item("Same Title", 900))
        // Both of the last two qualify; the site's order decides, and the wrong video never does.
        assertEquals(0, TitleMatch.best("Same Title", emptyList(), 0.0, rows)?.first?.durationSeconds)
        assertNull(TitleMatch.best("Missing", emptyList(), 0.0, rows))

        val stronger = listOf(item("Same Title", 900), item("Same Title Codi Vore", 901))
        val picked = TitleMatch.best("Same Title", listOf("Codi Vore"), 900.0, stronger)
        assertEquals("Same Title Codi Vore", picked?.first?.title)
        assertEquals(MatchConfidence.TITLE_AND_PERFORMER, picked?.second)
    }

    // ---- the shape the player consumes ------------------------------------------------------

    @Test
    fun `mode follows what the site actually served`() {
        val multi = ResolvedStream(
            site = TubeSite.XVIDEOS,
            pageUrl = "https://www.xvideos.com/video.x/1/a",
            masterUrl = "https://cdn/hls.m3u8",
            qualities = listOf(com.youssef.sitara.data.tube.PageQuality(0, "https://cdn/hls.m3u8")),
            variants = MasterPlaylist.parse(xvMaster, "https://cdn/x/hls.m3u8"),
            headers = emptyMap(),
        )
        assertEquals(QualityMode.TRACK, multi.mode)
        assertEquals(1080, multi.best?.height)

        val single = multi.copy(
            qualities = listOf(
                com.youssef.sitara.data.tube.PageQuality(1080, "https://cdn/1080.m3u8"),
                com.youssef.sitara.data.tube.PageQuality(720, "https://cdn/720.m3u8"),
            ),
            variants = MasterPlaylist.parse(phMaster, "https://cdn/1080.m3u8"),
        )
        assertEquals(QualityMode.SOURCE, single.mode)

        assertEquals(QualityMode.SINGLE, single.copy(qualities = single.qualities.take(1)).mode)
    }
}
