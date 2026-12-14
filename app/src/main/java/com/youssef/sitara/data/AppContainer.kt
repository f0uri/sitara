package com.youssef.sitara.data

import android.content.Context
import com.youssef.sitara.data.api.SitaraApi
import com.youssef.sitara.data.repository.CatalogueRepository
import com.youssef.sitara.data.store.LibraryStore
import com.youssef.sitara.data.store.SettingsStore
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

    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val api = SitaraApi(http)

    val repository = CatalogueRepository(api)

    val updater = Updater(context)
}
