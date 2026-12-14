package com.youssef.sitara.data.repository

import com.youssef.sitara.data.api.ApiUrls
import com.youssef.sitara.data.api.SitaraApi
import com.youssef.sitara.data.api.Term
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.api.VideoPage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** The three rows the home screen shows, plus the category strip. */
data class HomeRows(
    val newest: List<Video> = emptyList(),
    val trending: List<Video> = emptyList(),
    val popular: List<Video> = emptyList(),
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
     * The home rows. Each row is fetched independently and a row that fails is simply empty,
     * so one slow or refused call never blanks the whole screen.
     */
    suspend fun home(orientation: String = BrowseQuery.ORIENTATION_ALL): HomeRows = coroutineScope {
        val newest = async { row(BrowseQuery(orientation = orientation, sort = BrowseQuery.SORT_NEWEST)) }
        val trending = async { row(BrowseQuery(orientation = orientation, sort = BrowseQuery.SORT_TRENDING)) }
        val popular = async { row(BrowseQuery(orientation = orientation, sort = BrowseQuery.SORT_POPULAR)) }
        val categories = async { runCatching { api.metadata().categories }.getOrDefault(emptyList()) }
        HomeRows(
            newest = newest.await(),
            trending = trending.await(),
            popular = popular.await(),
            categories = categories.await(),
        )
    }

    private suspend fun row(query: BrowseQuery): List<Video> =
        runCatching { api.browse(query.copy(pageSize = 18)).results }.getOrDefault(emptyList())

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
