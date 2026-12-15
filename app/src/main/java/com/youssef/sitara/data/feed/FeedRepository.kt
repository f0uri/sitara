package com.youssef.sitara.data.feed

import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.data.tube.TubeItem
import com.youssef.sitara.data.tube.TubeSite

/** The feed's two tabs. Nothing from one ever appears in the other. */
enum class FeedTab(val id: String) {
    ARABIC("arab"),
    HENTAI("hentai"),
}

/**
 * The endless feed's pages, one source at a time.
 *
 * Each tab is its own listing on each site (the Arabic listing and the hentai listing), and the
 * app takes one source's own order, page after page, until that source runs out or fails. Only
 * then does it move to the next source, from its first page. Sources are never interleaved, so
 * what he sees is the order the site itself would show.
 */
class FeedRepository(
    private val resolver: StreamResolver,
    /** The persisted page for one list and one source: it is never asked for twice. */
    private val pageCursor: (String) -> Int = { 1 },
    private val setPageCursor: (String, Int) -> Unit = { _, _ -> },
) {

    /** Pages asked for in this session, so a page is never requested twice in one run either. */
    private val asked = mutableSetOf<String>()
    private val seen = mutableMapOf<FeedTab, MutableSet<String>>()
    private val source = mutableMapOf<FeedTab, Int>()

    /**
     * The next page of a tab that actually contains something new.
     *
     * One source at a time, its own order. If a page comes back with nothing new (the site added
     * videos and pushed everything down, so page N is what page N-1 was), the following page is
     * asked for at once, up to five pages, so he always ends up with new items. Only when every
     * source has run out does this return nothing.
     */
    suspend fun next(tab: FeedTab): List<TubeItem> {
        val sites = TubeSite.entries
        var index = source[tab] ?: 0
        var attempts = 0
        while (index < sites.size && attempts < MAX_PAGES_PER_CALL) {
            val site = sites[index]
            val key = tab.id + ":" + site.id
            val page = pageCursor(key)
            val url = if (tab == FeedTab.HENTAI) site.hentaiUrl else site.arabUrl
            attempts += 1
            val items = runCatching { resolver.listing(site, url, page) }.getOrDefault(emptyList())
            setPageCursor(key, page + 1)
            if (items.isNotEmpty()) {
                source[tab] = index
                val known = seen.getOrPut(tab) { mutableSetOf() }
                val fresh = items.filter { known.add(it.pageUrl) }
                if (fresh.isNotEmpty()) return fresh
                // Nothing new on this page: try the next one straight away.
                continue
            }
            // This source has nothing more (or is unreachable): the next one starts at its cursor.
            index += 1
            source[tab] = index
        }
        return emptyList()
    }

    fun reset(tab: FeedTab) {
        seen[tab] = mutableSetOf()
        source[tab] = 0
    }

    fun resetAll() {
        seen.clear()
        source.clear()
    }

    private companion object {
        const val MAX_PAGES_PER_CALL = 5
    }
}
