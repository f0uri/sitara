package com.youssef.sitara.data.repository

import com.youssef.sitara.data.api.ApiUrls
import com.youssef.sitara.data.api.SitaraApi
import com.youssef.sitara.data.api.Term
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.api.VideoPage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * The rows the home screen shows, plus the category strip.
 *
 * [forYou] is built from the last video he watched: its own categories and performers, minus
 * everything he has already seen. [watched] is the set every row was filtered against, kept so
 * the screen can tell a genuinely short row from a filtered one.
 */
data class HomeRows(
    val forYou: List<Video> = emptyList(),
    val newest: List<Video> = emptyList(),
    val categories: List<Term> = emptyList(),
)

/**
 * What the player screen loads. [signed] is false when the signed embed call failed and the
 * app fell back to the provider's permanent unsigned player, which still plays — the screen
 * says so instead of pretending the call worked.
 */
data class PlayTarget(val url: String, val signed: Boolean)

/**
 * The catalogue as the screens see it: browse pages, the home rows, and the player address.
 *
 * Pages are cached in memory only, keyed by the exact query string, so scrolling back up a
 * grid does not re-ask the provider. Nothing is written to disk: a cached catalogue is a
 * record of what he looked at, and this app keeps no such record.
 */
class CatalogueRepository(private val api: SitaraApi) {

    /** A row shorter than this is topped up from the next page rather than shown as a stub. */
    private val ROW_FLOOR = 12

    private val lock = Any()
    private val pages = HashMap<String, VideoPage>()

    suspend fun page(query: BrowseQuery, refresh: Boolean = false): VideoPage {
        val key = query.toQueryString()
        if (!refresh) {
            synchronized(lock) { pages[key] }?.let { return it }
        }
        val page = api.browse(query)
        synchronized(lock) { pages[key] = page }
        return page
    }

    /**
     * The home rows, always fetched fresh: nothing here comes from the page cache, because the
     * first thing he sees after opening the app must be what the provider has now.
     *
     * Every row is filtered against the watch history and then topped up from a second page of
     * the same query until it has [ROW_FLOOR] items, so hiding what he has seen never leaves a
     * stub row. A row that fails is simply empty; one slow call never blanks the screen.
     */
    suspend fun home(
        orientation: String = BrowseQuery.ORIENTATION_ALL,
        page: Int = 1,
    ): HomeRows = coroutineScope {
        val watched = containerHistoryIds()
        val newest = async {
            row(BrowseQuery(orientation = orientation, sort = BrowseQuery.SORT_NEWEST, page = page), watched)
        }
        val forYou = async { forYouRow(watched, orientation) }
        val categories = async { runCatching { api.metadata().categories }.getOrDefault(emptyList()) }
        HomeRows(
            forYou = forYou.await(),
            newest = newest.await(),
            categories = categories.await(),
        )
    }

    /** Filled by the container before the first call: the ids already in the history. */
    var historyIds: () -> Set<Long> = { emptySet() }

    private fun containerHistoryIds(): Set<Long> = runCatching { historyIds() }.getOrDefault(emptySet())

    /**
     * "مزيان ليك": what the last video he watched is made of, minus what he has watched.
     * Its first category and first performer are the two signals, in that order, because a
     * category returns a page worth of results where a performer often does not.
     */
    private suspend fun forYouRow(watched: Set<Long>, orientation: String): List<Video> {
        val last = historyIds().let { ids -> runCatching { ids }.getOrDefault(emptySet()) }
        if (last.isEmpty()) return emptyList()
        val seed = runCatching { api.video(historySeedId()) }.getOrNull() ?: return emptyList()
        val collected = LinkedHashMap<Long, Video>()
        val category = seed.categories.firstOrNull()?.slug
        if (category != null) {
            val query = BrowseQuery(
                orientation = orientation,
                categories = listOf(category),
                sort = BrowseQuery.SORT_POPULAR,
            )
            runCatching { api.browse(query.copy(pageSize = 18)) }.getOrNull()
                ?.results?.forEach { if (it.id !in watched) collected[it.id] = it }
        }
        if (collected.size < ROW_FLOOR) {
            val performer = seed.performers.firstOrNull()?.name
            if (!performer.isNullOrBlank()) {
                val query = BrowseQuery(
                    orientation = orientation,
                    search = performer,
                    sort = BrowseQuery.SORT_POPULAR,
                )
                runCatching { api.browse(query.copy(pageSize = 18)) }.getOrNull()
                    ?.results?.forEach { if (it.id !in watched) collected[it.id] = it }
            }
        }
        return collected.values.take(18)
    }

    /** The id of the video the "for you" row is built from: the newest entry in the history. */
    var historySeedId: () -> Long = { 0L }

    /** One row: fresh, filtered against the history, topped up to [ROW_FLOOR]. */
    private suspend fun row(query: BrowseQuery, watched: Set<Long>): List<Video> {
        val first = runCatching { api.browse(query.copy(pageSize = 18)) }.getOrNull() ?: return emptyList()
        val kept = first.results.filterNot { it.id in watched }.toMutableList()
        var next = first.next
        while (kept.size < ROW_FLOOR && next != null) {
            val more = runCatching { api.browse(query.copy(page = query.page + 1, pageSize = 18)) }
                .getOrNull() ?: break
            kept += more.results.filterNot { it.id in watched }
            next = more.next
        }
        return kept
    }

    /**
     * What to put under a video he is watching. The same categories and tags first, then the same
     * performers, minus the video itself and anything already in his history. The caller picks the
     * page, so two visits to the same video do not show the same grid.
     */
    suspend fun related(video: Video, page: Int = 1, limit: Int = 24): List<Video> = coroutineScope {
        val watched = containerHistoryIds()
        val categories = video.categories.map { it.slug }.filter { it.isNotBlank() }.take(2)
        val tags = video.tags.map { it.slug }.filter { it.isNotBlank() }.take(3)
        val performers = video.performers.map { it.slug }.filter { it.isNotBlank() }.take(2)
        val byTheme = async {
            if (categories.isEmpty() && tags.isEmpty()) {
                emptyList()
            } else {
                row(
                    BrowseQuery(
                        categories = categories,
                        tags = tags,
                        sort = BrowseQuery.SORT_POPULAR,
                        page = page,
                    ),
                    watched,
                )
            }
        }
        val byPerformer = async {
            if (performers.isEmpty()) {
                emptyList()
            } else {
                row(
                    BrowseQuery(
                        performers = performers,
                        sort = BrowseQuery.SORT_POPULAR,
                        page = page,
                    ),
                    watched,
                )
            }
        }
        relatedPicks(byTheme.await(), byPerformer.await(), video.id, watched, limit)
    }

    companion object {
        /**
         * The grid's final shape: the themed results first, then the performer ones, the video he
         * is watching and anything already watched dropped, each video once, and a hard limit.
         */
        fun relatedPicks(
            byTheme: List<Video>,
            byPerformer: List<Video>,
            currentId: Long,
            watched: Set<Long>,
            limit: Int,
        ): List<Video> = (byTheme + byPerformer)
            .filter { it.id != currentId && it.id !in watched }
            .distinctBy { it.id }
            .take(limit)
    }

    /**
     * The player address for one video, asked for fresh on every play. The signed URL lives
     * about two hours and the token inside it ninety seconds, so it is never stored.
     */
    suspend fun playTarget(id: Long): PlayTarget {
        val signed = runCatching { api.embed(id).playerUrl }.getOrNull()
        if (!signed.isNullOrBlank()) return PlayTarget(signed, true)
        return PlayTarget(ApiUrls.unsignedPlayer(id), false)
    }

    /** One catalogue row, for the player's own resolution and its title. */
    suspend fun video(id: Long): Video? = runCatching { api.video(id) }.getOrNull()

    suspend fun terms(kind: String, search: String? = null): List<Term> =
        runCatching { api.taxonomy(kind = kind, search = search, perPage = 60).results }
            .getOrDefault(emptyList())
}
