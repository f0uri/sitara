package com.youssef.sitara.data.store

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One site in the تصفّح tab: the address it opens on, and the label he sees on its chip. */
@Serializable
data class SiteEntry(
    val id: String,
    val url: String,
    val label: String,
)

/**
 * The sites he browses, in his order, kept on the phone. Seeded with the listings the app already
 * knows so the tab is useful before he touches anything, and every one of them can be deleted.
 */
class SiteStore(context: Context) {

    private val file = java.io.File(context.filesDir, "browse-sites.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

    fun load(): List<SiteEntry> {
        val text = runCatching { if (file.exists()) file.readText() else null }.getOrNull()
        val stored = text?.let {
            runCatching {
                json.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(SiteEntry.serializer()),
                    it,
                )
            }.getOrNull()
        }
        return stored ?: seed()
    }

    fun save(sites: List<SiteEntry>) {
        runCatching {
            file.writeText(json.encodeToString(kotlinx.serialization.builtins.ListSerializer(SiteEntry.serializer()), sites))
        }
    }

    /** The six listings the app already ships with, so the tab is not empty on a fresh install. */
    fun seed(): List<SiteEntry> = com.youssef.sitara.data.tube.TubeSite.entries.flatMap { site ->
        listOf(
            SiteEntry(id = site.id + "-arab", url = site.arabUrl, label = hostOf(site.arabUrl)),
            SiteEntry(id = site.id + "-hentai", url = site.hentaiUrl, label = hostOf(site.hentaiUrl)),
        )
    }

    companion object {
        /** The address's own host, never an invented name. */
        fun hostOf(url: String): String =
            runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: url

        /** A clean address from whatever he typed. */
        fun normalise(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://" + trimmed
            }
            val uri = runCatching { java.net.URI(withScheme) }.getOrNull() ?: return null
            if (uri.host.isNullOrBlank()) return null
            return withScheme
        }
    }
}
