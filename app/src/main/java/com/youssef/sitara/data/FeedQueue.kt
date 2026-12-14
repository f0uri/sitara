package com.youssef.sitara.data

/**
 * The list the player was opened from, so it can autoplay what comes next.
 *
 * Held in memory only: it is the order on screen at this moment, not a record of anything.
 * A reference is either `id:<catalogue id>` or `tube:<page address>`, which is what the player
 * route takes.
 */
object FeedQueue {

    private var refs: List<String> = emptyList()

    /** The same list with the few facts a grid card needs, so the watch page needs no new call. */
    private var related: List<RelatedVideo> = emptyList()

    fun set(refs: List<String>, related: List<RelatedVideo> = emptyList()) {
        this.refs = refs
        this.related = related
    }

    /** Everything in the list he came from, so the watch screen can exclude all of it. */
    fun refs(): List<String> = refs

    /** The queue without the video being watched, in the order he was scrolling it. */
    fun relatedExcept(current: String): List<RelatedVideo> = related.filter { it.ref != current }

    fun next(current: String): String? {
        val index = refs.indexOf(current)
        return if (index >= 0 && index + 1 < refs.size) refs[index + 1] else null
    }

    fun refForId(id: Long): String = "id:$id"

    fun video(ref: String, title: String, thumbnail: String?, durationSeconds: Int, studio: String?): RelatedVideo =
        RelatedVideo(ref, title, thumbnail, durationSeconds, studio)

    fun refForTube(pageUrl: String): String = "tube:$pageUrl"
}

/** One card of the watch page's grid. */
data class RelatedVideo(
    val ref: String,
    val title: String,
    val thumbnail: String?,
    val durationSeconds: Int,
    val studio: String?,
)
