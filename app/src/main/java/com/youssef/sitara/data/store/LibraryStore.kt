package com.youssef.sitara.data.store

import android.content.Context
import com.youssef.sitara.data.api.Video
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One saved row: enough to draw a card, nothing more. */
@Serializable
data class LibraryEntry(
    val id: Long = 0L,
    val title: String = "",
    val thumbnail: String? = null,
    val at: Long = 0L,
)

/**
 * Watch history and favourites, as two small JSON lists in the app's private preferences.
 *
 * No database, because there is nothing here worth a schema: a couple of hundred ids and
 * titles. The history stays on this device, is capped, and is one tap to erase.
 */
class LibraryStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun history(): List<LibraryEntry> = read(KEY_HISTORY)

    fun favourites(): List<LibraryEntry> = read(KEY_FAVOURITES)

    fun isFavourite(id: Long): Boolean = favourites().any { it.id == id }

    fun record(video: Video) {
        val entry = LibraryEntry(video.id, video.title, video.thumbnail, System.currentTimeMillis())
        val next = (listOf(entry) + history().filterNot { it.id == video.id }).take(MAX_HISTORY)
        write(KEY_HISTORY, next)
    }

    /** Returns true when the video is a favourite after the tap. */
    fun toggleFavourite(video: Video): Boolean {
        val current = favourites()
        val already = current.any { it.id == video.id }
        val next = if (already) {
            current.filterNot { it.id == video.id }
        } else {
            listOf(LibraryEntry(video.id, video.title, video.thumbnail, System.currentTimeMillis())) + current
        }
        write(KEY_FAVOURITES, next)
        return !already
    }

    fun clearHistory() = prefs.edit().remove(KEY_HISTORY).apply()

    private fun read(key: String): List<LibraryEntry> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<LibraryEntry>>(raw) }.getOrDefault(emptyList())
    }

    private fun write(key: String, value: List<LibraryEntry>) {
        runCatching { prefs.edit().putString(key, json.encodeToString(value)).apply() }
    }

    companion object {
        const val PREFS = "sitara_library"
        private const val KEY_HISTORY = "history"
        private const val KEY_FAVOURITES = "favourites"
        private const val MAX_HISTORY = 200
    }
}
