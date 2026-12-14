package com.youssef.sitara.data.tube

import java.net.URI

/**
 * One variant line of an HLS master playlist.
 *
 * The label is what the quality menu shows: the height when the playlist states it, the
 * playlist's own name when it only states a name, and the bandwidth when it states neither.
 */
data class Variant(
    val width: Int,
    val height: Int,
    val bandwidth: Long,
    val name: String,
    val url: String,
) {
    val label: String
        get() = when {
            height > 0 -> "${height}p"
            name.isNotBlank() -> name
            bandwidth > 0 -> "${bandwidth / 1000} kbps"
            else -> "Auto"
        }

    val pixels: Int get() = width * height
}

/**
 * An HLS master playlist, parsed. Pure on purpose: every rule about which quality is which is
 * decided here and pinned by a unit test, so the player only has to draw it.
 */
object MasterPlaylist {

    /** Highest resolution first, the order the quality menu wants. */
    fun sorted(variants: List<Variant>): List<Variant> =
        variants.sortedWith(compareByDescending<Variant> { it.pixels }.thenByDescending { it.bandwidth })

    fun best(variants: List<Variant>): Variant? = sorted(variants).firstOrNull()

    /**
     * Parses `#EXT-X-STREAM-INF` lines. Attribute values may be quoted and may contain commas
     * (`CODECS="avc1.640028,mp4a.40.2"`), so the split has to respect quotes; a variant's URI is
     * the next line that is not a tag.
     */
    fun parse(text: String, baseUrl: String): List<Variant> {
        val out = mutableListOf<Variant>()
        var pending: Map<String, String>? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                pending = attributes(line.removePrefix("#EXT-X-STREAM-INF:"))
                continue
            }
            if (line.startsWith("#")) continue
            val attrs = pending ?: continue
            pending = null
            out += Variant(
                width = attrs["RESOLUTION"]?.substringBefore('x')?.toIntOrNull() ?: 0,
                height = attrs["RESOLUTION"]?.substringAfter('x', "")?.toIntOrNull() ?: 0,
                bandwidth = attrs["BANDWIDTH"]?.toLongOrNull() ?: 0L,
                name = attrs["NAME"].orEmpty(),
                url = absolute(baseUrl, line),
            )
        }
        return out
    }

    /** Resolves a variant URI, which in every playlist we have seen is relative. */
    fun absolute(baseUrl: String, reference: String): String = runCatching {
        URI(baseUrl).resolve(reference.trim()).toString()
    }.getOrDefault(reference.trim())

    private fun attributes(text: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val token = StringBuilder()
        var quoted = false
        val parts = mutableListOf<String>()
        for (c in text) {
            when {
                c == '"' -> { quoted = !quoted; token.append(c) }
                c == ',' && !quoted -> { parts += token.toString(); token.clear() }
                else -> token.append(c)
            }
        }
        if (token.isNotEmpty()) parts += token.toString()
        for (part in parts) {
            val key = part.substringBefore('=', "").trim()
            val value = part.substringAfter('=', "").trim().trim('"')
            if (key.isNotEmpty()) map[key] = value
        }
        return map
    }
}
