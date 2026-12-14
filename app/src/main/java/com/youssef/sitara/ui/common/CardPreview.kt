@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.youssef.sitara.ui.common

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import com.youssef.sitara.data.store.SettingsStore
import com.youssef.sitara.data.tube.ResolvedStream
import com.youssef.sitara.data.tube.StreamResolver
import kotlinx.coroutines.delay

/** Whether a preview may run here: switched on, and on Wi-Fi unless he allowed mobile data. */
fun previewAllowed(context: Context, settings: SettingsStore): Boolean {
    if (!settings.previewEnabled) return false
    if (!settings.previewOnWifiOnly) return true
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}

/** The speaker choice, for this session only: it is a moment's preference, not a setting. */
object PreviewAudio {
    var unmuted: Boolean = false
}

/**
 * The muted clip on the card he is holding: one player, released the moment the card stops being
 * previewed, so two previews are never alive. It stops itself after a few seconds.
 */
@Composable
fun CardPreview(
    stream: ResolvedStream,
    unmuted: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(stream.masterUrl) {
        val headers = stream.headers
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(headers["User-Agent"] ?: StreamResolver.USER_AGENT)
            .setDefaultRequestProperties(headers)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(HlsMediaSource.Factory(http))
            .build()
            .apply { repeatMode = Player.REPEAT_MODE_OFF }
    }

    DisposableEffect(player) {
        player.setMediaItem(
            MediaItem.Builder()
                .setUri(stream.masterUrl)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build()
        )
        player.prepare()
        player.playWhenReady = true
        onDispose { player.release() }
    }

    LaunchedEffect(player, unmuted) {
        player.volume = if (unmuted) 1f else 0f
    }

    // A few seconds is the whole clip; it never runs on.
    LaunchedEffect(player) {
        delay(6_000)
        player.pause()
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                this.player = player
            }
        },
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    )
}
