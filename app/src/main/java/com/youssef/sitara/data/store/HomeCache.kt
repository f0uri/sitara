package com.youssef.sitara.data.store

import android.content.Context
import com.youssef.sitara.data.repository.HomeRows
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The home's first page, kept on disk so a cold open paints something immediately instead of
 * sitting on a blank screen while the network answers. It is a seed, never an answer: the screen
 * always refreshes behind it, and a pull-to-refresh never reads it.
 */
class HomeCache(context: Context) {

    private val file = File(context.filesDir, "home-first-page.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Volatile
    private var memory: HomeRows? = null

    fun read(): HomeRows? {
        memory?.let { return it }
        val text = runCatching { if (file.exists()) file.readText() else null }.getOrNull()
            ?: return null
        val rows = runCatching { json.decodeFromString<HomeRows>(text) }.getOrNull()
        memory = rows
        return rows
    }

    fun write(rows: HomeRows) {
        memory = rows
        runCatching {
            val text = json.encodeToString(HomeRows.serializer(), rows)
            file.writeText(text)
        }
    }

    fun clear() {
        memory = null
        runCatching { file.delete() }
    }
}
