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
    /** Where this tab should continue from, so an open never restarts at page one. */
    private val startPage: (FeedTab) -> Int = { 1 },
    /** Called with the next page once a page has been served, so the next open moves forward. */
    private val onPageUsed: (FeedTab, Int) -> Unit = { _, _ -> },
) {

    private val cursors = mutableMapOf<FeedTab, Int>()
    private val seen = mutableMapOf<FeedTab, MutableSet<String>>()
    private val source = mutableMapOf<FeedTab, Int>()

    /** One page of a tab in the current source's order, or empty when every source is exhausted. */
    suspend fun next(tab: FeedTab): List<TubeItem> {
        val sites = TubeSite.entries
        var index = source[tab] ?: 0
        while (index < sites.size) {
            val site = sites[index]
            val page = cursors[tab] ?: startPage(tab).coerceAtLeast(1)
            val url = if (tab == FeedTab.HENTAI) site.hentaiUrl else site.arabUrl
            val items = runCatching { resolver.listing(site, url, page) }.getOrDefault(emptyList())
            if (items.isNotEmpty()) {
                source[tab] = index
                val known = seen.getOrPut(tab) { mutableSetOf() }
                val fresh = items.filter { known.add(it.pageUrl) }
                cursors[tab] = page + 1
                onPageUsed(tab, page + 1)
                return fresh
            }
            // This source has nothing more (or is unreachable): start the next one from page one.
            index += 1
            source[tab] = index
            cursors[tab] = 1
            seen[tab] = mutableSetOf()
        }
        return emptyList()
    }

    /** Back to the first page of the first source: the next call starts the section again. */
    fun reset(tab: FeedTab) {
        cursors.remove(tab)
        seen.remove(tab)
        source.remove(tab)
    }

    fun resetAll() {
        cursors.clear()
        seen.clear()
        source.clear()
    }
}
