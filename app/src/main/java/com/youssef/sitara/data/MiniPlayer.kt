package com.youssef.sitara.data

import com.youssef.sitara.data.tube.ResolvedStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the small window is playing, and where it came from so a tap can go back to it. */
data class MiniSession(
    val stream: ResolvedStream,
    val title: String,
    val videoId: Long,
    val pageUrl: String?,
)

/**
 * The video that keeps playing in the small window after he leaves the player.
 *
 * In the app only: it dies when the app goes to the background or is killed, which is the
 * behaviour that was asked for. No service, no notification.
 */
object MiniPlayer {

    private val _session = MutableStateFlow<MiniSession?>(null)
    val session: StateFlow<MiniSession?> = _session.asStateFlow()

    fun start(session: MiniSession) {
        _session.value = session
    }

    fun stop() {
        _session.value = null
    }
}
