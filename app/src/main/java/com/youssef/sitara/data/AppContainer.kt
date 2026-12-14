package com.youssef.sitara.data

import android.content.Context
import com.youssef.sitara.data.api.SitaraApi
import com.youssef.sitara.data.repository.CatalogueRepository
import com.youssef.sitara.data.store.LibraryStore
import com.youssef.sitara.data.store.HomeCache
import com.youssef.sitara.data.store.ProgressStore
import com.youssef.sitara.data.store.SettingsStore
import com.youssef.sitara.data.feed.FeedRepository
import com.youssef.sitara.data.feed.FeedTab
import com.youssef.sitara.data.search.SearchRepository
import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.util.Updater
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * The app's whole dependency graph, built once per process: one HTTP client, one catalogue,
 * two stores and the updater. Small enough that a framework would cost more than it saves.
 */
class AppContainer(context: Context) {

    val settings = SettingsStore(context)

    val library = LibraryStore(context)

    /** Resume positions and the playback speed he last chose. */
    val progress = ProgressStore(context)

    /** The home's first page on disk, so a cold open is never a blank screen. */
    val homeCache = HomeCache(context)

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * The catalogue gets its own client with hard ceilings: a slow or dead provider must be
     * skipped quietly instead of holding a screen. Tube fetches keep the longer one, because a
     * page load is a bigger download than a JSON row.
     */
    private val apiHttp: OkHttpClient = http.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(9, TimeUnit.SECONDS)
        .build()

    val api = SitaraApi(apiHttp)

    val repository = CatalogueRepository(api).apply {
        // The home rows hide what he has already watched, and the "for you" row is built from
        // the last thing he watched. Both read the library, never a copy of it.
        historyIds = { library.history().map { it.id }.toSet() }
    }

    /** Reads a tube page and returns the stream it serves, on every play. */
    val tube = StreamResolver(http)

    /** The endless feed: two tabs, one page at a time, each tab continuing where it stopped. */
    val feed = FeedRepository(
        resolver = tube,
        startPage = { tab ->
            when (tab) {
                FeedTab.ARABIC -> settings.arabNextPage
                FeedTab.HENTAI -> settings.hentaiNextPage
            }
        },
        onPageUsed = { tab, next ->
            when (tab) {
                FeedTab.ARABIC -> settings.arabNextPage = next
                FeedTab.HENTAI -> settings.hentaiNextPage = next
            }
        },
    )

    /** One search across the catalogue and every site, merged and ranked. */
    val search = SearchRepository(api, tube)

    val updater = Updater(context)
}
