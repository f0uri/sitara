package com.youssef.sitara

import com.youssef.sitara.data.tube.TubeSite
import com.youssef.sitara.ui.browser.AdBlock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two rules the browsing mode rests on: which page is one video, and which host is an ad.
 * The addresses here are real shapes taken from the sites' own listings.
 */
class BrowserRulesTest {

    @Test
    fun `a video page on each site is recognised`() {
        assertTrue(
            TubeSite.isVideoPage(
                "https://www.xvideos.com/video.opphffm1721/big_ass_french_arab_girl_gets_pounded"
            )
        )
        assertTrue(TubeSite.isVideoPage("https://www.xnxx.com/video-1c54q138/lara_croft_3d"))
        assertTrue(
            TubeSite.isVideoPage("https://www.pornhub.com/view_video.php?viewkey=68a1b2c3d4")
        )
    }

    @Test
    fun `a listing is not a video page`() {
        assertFalse(TubeSite.isVideoPage("https://www.xvideos.com/tags/arab"))
        assertFalse(TubeSite.isVideoPage("https://www.xvideos.com/tags/arab/2"))
        assertFalse(TubeSite.isVideoPage("https://www.xnxx.com/search/hentai"))
        assertFalse(TubeSite.isVideoPage("https://www.pornhub.com/video/search?search=arab"))
        assertFalse(TubeSite.isVideoPage("https://example.com/video.abc/x"))
    }

    @Test
    fun `third party ad hosts are blocked`() {
        assertTrue(AdBlock.shouldBlock("https://syndication.exoclick.com/ads.php?x=1"))
        assertTrue(AdBlock.shouldBlock("https://s.juicyads.com/jads.php"))
        assertTrue(AdBlock.shouldBlock("https://securepubads.g.doubleclick.net/tag/js/gpt.js"))
        assertTrue(AdBlock.shouldBlock("https://www.google-analytics.com/collect"))
    }

    @Test
    fun `the sites and their media cdns are never blocked`() {
        assertFalse(AdBlock.shouldBlock("https://www.xvideos.com/tags/arab"))
        assertFalse(AdBlock.shouldBlock("https://hls-cdn77.xvideos-cdn.com/x/hls.m3u8"))
        assertFalse(AdBlock.shouldBlock("https://www.xnxx.com/search/arab"))
        assertFalse(AdBlock.shouldBlock("https://cdn77.xnxx-cdn.com/video/x.ts"))
        assertFalse(AdBlock.shouldBlock("https://www.pornhub.com/view_video.php?viewkey=abc"))
        assertFalse(AdBlock.shouldBlock("https://ev-h.phncdn.com/hls/x.m3u8"))
    }

    @Test
    fun `an unreadable address is left alone`() {
        assertFalse(AdBlock.shouldBlock("not a url at all"))
    }
}
