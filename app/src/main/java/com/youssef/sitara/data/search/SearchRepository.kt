package com.youssef.sitara.data.search

import com.youssef.sitara.data.api.SitaraApi
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.BrowseQuery
import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.data.tube.TubeItem
import com.youssef.sitara.data.tube.TubeSite
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** One search result, whichever source it came from. */
sealed interface SearchHit {
    val title: String
    val thumbnail: String?
    val durationSeconds: Int

    data class Catalogue(val video: Video) : SearchHit {
        override val title: String get() = video.title
        override val thumbnail: String? get() = video.thumbnail
        override val durationSeconds: Int get() = video.durationSeconds.toInt()
    }

    data class Tube(val item: TubeItem) : SearchHit {
        override val title: String get() = item.title
        override val thumbnail: String? get() = item.thumbnail
        override val durationSeconds: Int get() = item.durationSeconds
    }
}

/**
 * A page of results plus an honest note about the sources that came back thin.
 *
 * The note never names a source: it only says that one or more of them returned little for this
 * term, so a short list is never presented as if it were everything.
 */
data class SearchResults(
    val hits: List<SearchHit> = emptyList(),
    val thin: Boolean = false,
    val hasMore: Boolean = false,
)

/**
 * One search, the way the sites themselves do it.
 *
 * The catalogue's own search is asked first, with its own paging and its own order, page after
 * page, and nothing is re-sorted or re-ranked on the way through. Only when the catalogue fails or
 * has nothing for the term do the sites' own searches answer, and then each site keeps its own
 * order in its own block: no interleaving, so what he sees is what the site would show.
 */
class SearchRepository(
    private val api: SitaraApi,
    private val tube: StreamResolver,
) {

    suspend fun search(text: String, page: Int = 1): SearchResults {
        val term = text.trim()
        if (term.isEmpty()) return SearchResults()

        // 1. The catalogue, its order, its paging.
        val catalogue = runCatching {
            api.browse(BrowseQuery(search = term, page = page, pageSize = 18))
        }.getOrNull()

        if (catalogue != null && catalogue.results.isNotEmpty()) {
            return SearchResults(
                hits = catalogue.results.map { SearchHit.Catalogue(it) },
                thin = false,
                hasMore = catalogue.next != null,
            )
        }

        // 2. Only now the sites, first page only, each site in its own order.
        if (page > 1) return SearchResults()
        val blocks = coroutineScope {
            TubeSite.entries.map { site ->
                async { runCatching { tube.search(site, term) }.getOrDefault(emptyList()) }
            }.map { it.await() }
        }
        val hits = blocks.flatMap { items -> items.map { SearchHit.Tube(it) } }
        return SearchResults(
            hits = hits,
            thin = blocks.all { it.isEmpty() },
            hasMore = false,
        )
    }
}
