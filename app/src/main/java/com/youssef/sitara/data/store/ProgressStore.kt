package com.youssef.sitara.data.store

import android.content.Context

/**
 * Where each video was left, and the playback speed he last chose.
 *
 * Keyed by the player's own reference (a catalogue id or a tube page address), stored in the
 * app's private preferences, and dropped as soon as a video is watched to the end so a
 * finished video starts from the beginning next time.
 */
class ProgressStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun position(ref: String): Long = prefs.getLong(KEY_PREFIX + ref, 0L)

    fun save(ref: String, positionMs: Long, durationMs: Long) {
        val finished = durationMs > 0 && positionMs > durationMs - FINISHED_MARGIN_MS
        if (finished || positionMs < START_MARGIN_MS) {
            prefs.edit().remove(KEY_PREFIX + ref).apply()
        } else {
            prefs.edit().putLong(KEY_PREFIX + ref, positionMs).apply()
        }
    }

    fun clear(ref: String) = prefs.edit().remove(KEY_PREFIX + ref).apply()

    /** The speed the player opens with, 1x until he changes it. */
    var speed: Float
        get() = prefs.getFloat(KEY_SPEED, 1f)
        set(value) = prefs.edit().putFloat(KEY_SPEED, value).apply()

    private companion object {
        const val PREFS = "sitara_progress"
        const val KEY_PREFIX = "at:"
        const val KEY_SPEED = "speed"

        /** Under fifteen seconds in, there is nothing worth resuming. */
        const val START_MARGIN_MS = 15_000L

        /** Within fifteen seconds of the end, the video counts as watched. */
        const val FINISHED_MARGIN_MS = 15_000L
    }
}
