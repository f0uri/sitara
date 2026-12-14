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

    fun set(refs: List<String>) {
        this.refs = refs
    }

    fun next(current: String): String? {
        val index = refs.indexOf(current)
        return if (index >= 0 && index + 1 < refs.size) refs[index + 1] else null
    }

    fun refForId(id: Long): String = "id:$id"

    fun refForTube(pageUrl: String): String = "tube:$pageUrl"
}
