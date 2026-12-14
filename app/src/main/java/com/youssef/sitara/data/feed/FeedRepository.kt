package com.youssef.sitara.data.feed

import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.data.tube.TubeItem
import com.youssef.sitara.data.tube.TubeSite
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** The feed's two tabs. Nothing from one ever appears in the other. */
enum class FeedTab(val id: String) {
    ARABIC("arab"),
    HENTAI("hentai"),
}

/**
 * The endless feed's pages.
 *
 * Each page is one request per site, taken round-robin so the feed does not read as three blocks
 * in a row, with duplicates dropped by page address. The cursor lives here so a tab keeps its
 * place while the other tab is open, and it is reset only when he asks for a refresh.
 */
class FeedRepository(private val resolver: StreamResolver) {

    private val cursors = mutableMapOf<FeedTab, Int>()
    private val seen = mutableMapOf<FeedTab, MutableSet<String>>()

    /** One page of a tab, or an empty list when the sites have nothing more. */
    suspend fun next(tab: FeedTab): List<TubeItem> = coroutineScope {
        val page = cursors[tab] ?: 1
        val perSite = TubeSite.entries.map { site ->
            async {
                val url = if (tab == FeedTab.HENTAI) site.hentaiUrl else site.arabUrl
                runCatching { resolver.listing(site, url, page) }.getOrDefault(emptyList())
            }
        }.map { it.await() }

        val merged = roundRobin(perSite)
        val known = seen.getOrPut(tab) { mutableSetOf() }
        val fresh = merged.filter { known.add(it.pageUrl) }
        if (perSite.any { it.isNotEmpty() }) cursors[tab] = page + 1
        fresh
    }

    /** Back to the first page: the next call starts the feed again. */
    fun reset(tab: FeedTab) {
        cursors.remove(tab)
        seen.remove(tab)
    }

    fun resetAll() {
        cursors.clear()
        seen.clear()
    }

    private fun roundRobin(lists: List<List<TubeItem>>): List<TubeItem> {
        val out = mutableListOf<TubeItem>()
        val longest = lists.maxOfOrNull { it.size } ?: 0
        for (index in 0 until longest) {
            lists.forEach { list -> list.getOrNull(index)?.let { out += it } }
        }
        return out
    }
}
