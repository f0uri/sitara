package com.youssef.sitara

import com.youssef.sitara.data.api.Embed
import com.youssef.sitara.data.api.TermPage
import com.youssef.sitara.data.api.VideoPage
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * These are real response bodies captured from the provider on 2026-12-14, with the long text
 * fields shortened. They are the reason the parsers can be trusted without a network: the app
 * decodes exactly these shapes, including fields the openapi does not document (duration,
 * tpdb_*, available_hosts) which must be ignored rather than break a page.
 */
class ModelsParsingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Test
    fun aBrowsePageDecodesWithItsExtraFields() {
        val page = json.decodeFromString<VideoPage>(BROWSE)
        assertEquals(359652, page.count)
        assertEquals(1, page.results.size)
        val video = page.results[0]
        assertEquals(7242203L, video.id)
        assertEquals("Cherry Kiss Ls - Example Scene", video.title)
        assertEquals(3125.0, video.durationSeconds, 0.001)
        assertEquals(924, video.viewCount)
        assertEquals("Lancelot Styles evolution", video.studioName)
        assertEquals(1, video.categories.size)
        assertEquals("Anal", video.categories[0].name)
        assertEquals(1, video.tags.size)
        assertEquals("Cherry Kiss Ls", video.performers[0].name)
        assertEquals("Cherry Kiss Ls", video.castLine)
    }

    @Test
    fun aRowWithoutAStudioDecodes() {
        val page = json.decodeFromString<VideoPage>(BROWSE_NO_STUDIO)
        val video = page.results[0]
        assertNull(video.studio)
        assertNull(video.studioName)
        assertTrue(video.performers.isEmpty())
        assertEquals("", video.castLine)
    }

    @Test
    fun theEmbedResponseDecodes() {
        val embed = json.decodeFromString<Embed>(EMBED)
        assertEquals(7242203L, embed.videoId)
        assertTrue(embed.playerUrl.startsWith("https://adultembed.com/player/embed/7242203/"))
        assertTrue(embed.playerUrl.contains("sig="))
        assertTrue(embed.embedCode.contains("iframe"))
    }

    @Test
    fun aTaxonomyPageDecodes() {
        val page = json.decodeFromString<TermPage>(TAXONOMY)
        assertEquals("categories", page.list)
        assertEquals(30848, page.count)
        assertEquals(2, page.results.size)
        assertEquals("Big Tits", page.results[0].name)
        assertEquals(79182, page.results[0].videoCount)
        // The provider sends the ready-made query fragment, not the bare slug.
        assertEquals("categories=big-tits", page.results[0].filter)
    }

    private companion object {
        const val BROWSE = """
        {"count":359652,"next":"https://adultembed.com/api/database/browse/?page=2","previous":null,
        "results":[{"id":7242203,"title":"Cherry Kiss Ls - Example Scene","slug":"cherry-kiss-ls-example",
        "description":"","thumbnail":"https://example.test/thumb.webp","duration":"00:52:05",
        "duration_seconds":3125.0,"resolution":"","view_count":924,"like_count":0,"dislike_count":0,
        "rating":0,"content_type":"scene",
        "categories":[{"id":2029,"name":"Anal","slug":"anal","description":"","video_count":23425}],
        "tags":[{"id":1099,"name":"Anal","slug":"anal","video_count":49900}],
        "performers":[{"id":52528,"name":"Cherry Kiss Ls","slug":"cherry-kiss-ls","bio":"","verified":false,
        "video_count":14,"view_count":0}],
        "studio":{"id":7995,"name":"Lancelot Styles evolution","slug":"lancelot-styles-evolution","network_name":"Anal Vids"},
        "tpdb_match_status":"matched","tpdb_rating":0.0,"tpdb_background_url":"https://example.test/bg.jpg",
        "available_hosts":["Doodstream"],"primary_source_type":"embed",
        "published_at":"2026-12-09T19:07:02.450242Z","last_updated":"2026-12-10T09:13:18.082817Z"}]}
        """

        const val BROWSE_NO_STUDIO = """
        {"count":1,"next":null,"previous":null,
        "results":[{"id":7246513,"title":"Example","slug":"example","description":"",
        "thumbnail":"https://example.test/t.webp","duration":null,"duration_seconds":0,
        "resolution":"","view_count":0,"like_count":0,"dislike_count":0,"rating":0,
        "content_type":"amateur","categories":[],"tags":[],"performers":[],"studio":null,
        "tpdb_match_status":"unmatched","tpdb_rating":null,"tpdb_background_url":"",
        "available_hosts":["Doodstream"],"primary_source_type":"embed",
        "published_at":"2026-12-14T14:39:43.861694Z","last_updated":"2026-12-14T14:39:43.862150Z"}]}
        """

        const val EMBED = """
        {"player_url":"https://adultembed.com/player/embed/7242203/?sig=762621da6d377fa13a0503ce&exp=1797267011&d=example.com&k=0",
        "video_id":7242203,"title":"Cherry Kiss Ls - Example Scene",
        "embed_code":"<iframe src=\"https://adultembed.com/player/embed/7242203/?sig=x&exp=1&d=example.com&k=0&autoplay=1\" width=\"100%\" height=\"100%\" frameborder=\"0\" allowfullscreen></iframe>"}
        """

        const val TAXONOMY = """
        {"list":"categories","count":30848,"page":1,"per_page":2,"pages":15424,
        "next":"https://adultembed.com/api/taxonomy/categories/?per_page=2&ordering=popular&page=2",
        "previous":null,"filter_param":"categories",
        "results":[{"id":2040,"name":"Big Tits","slug":"big-tits","video_count":79182,
        "filter":"categories=big-tits","videos_url":"https://adultembed.com/api/database/browse/?categories=big-tits"},
        {"id":2231,"name":"Small Ass","slug":"small-ass","video_count":68308,
        "filter":"categories=small-ass","videos_url":"https://adultembed.com/api/database/browse/?categories=small-ass"}]}
        """
    }
}
