package com.youssef.sitara.data.search

import com.youssef.sitara.data.api.SitaraApi
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.BrowseQuery
import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.data.tube.TitleMatch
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
 * One search across everything the app can reach: the catalogue plus each site's own search,
 * merged, de-duplicated by title, and ranked so an exact title match comes first.
 *
 * Site searches are asked once per term (their paging differs from the catalogue's), and the
 * catalogue keeps paging as he scrolls, so a search always returns a full page rather than the
 * handful one source happened to have.
 */
class SearchRepository(
    private val api: SitaraApi,
    private val tube: StreamResolver,
) {

    suspend fun search(text: String, page: Int = 1): SearchResults {
        val term = text.trim()
        if (term.isEmpty()) return SearchResults()

        val catalogue = coroutineScope {
            async { runCatching { api.browse(BrowseQuery(search = term, page = page, pageSize = 18)) }.getOrNull() }
        }
        val sites = if (page == 1) {
            coroutineScope {
                TubeSite.entries.map { site ->
                    async { runCatching { tube.search(site, term) }.getOrDefault(emptyList()) }
                }.map { it.await() }
            }
        } else {
            emptyList()
        }

        val page1 = catalogue.await()
        val hits = buildList {
            page1?.results?.forEach { add(SearchHit.Catalogue(it)) }
            sites.flatten().forEach { add(SearchHit.Tube(it)) }
        }

        val seenTitles = mutableSetOf<String>()
        val unique = hits.filter { hit ->
            val key = TitleMatch.normalise(hit.title)
            key.isNotEmpty() && seenTitles.add(key)
        }

        val exact = TitleMatch.normalise(term)
        val ranked = unique.sortedByDescending { TitleMatch.normalise(it.title) == exact }

        return SearchResults(
            hits = ranked,
            thin = sites.isNotEmpty() && sites.any { it.size <= 3 },
            hasMore = page1?.next != null || sites.any { it.isNotEmpty() },
        )
    }
}
