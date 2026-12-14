@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.youssef.sitara.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import com.youssef.sitara.R
import com.youssef.sitara.data.MiniSession
import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The small window over the app: the video keeps playing, a tap goes back to the watch page and
 * the cross closes it. One player of its own, released the moment the window closes.
 */
@Composable
fun MiniPlayerHost(
    session: MiniSession,
    onOpen: (MiniSession) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember(session.stream.masterUrl) {
        val headers = session.stream.headers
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
                .setUri(session.stream.masterUrl)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build()
        )
        player.prepare()
        player.playWhenReady = true
        onDispose { player.release() }
    }

    Box(modifier = modifier.size(width = 168.dp, height = 94.dp)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = player
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black)
                .tapClickable { onOpen(session) },
        )
        Icon(
            imageVector = Icons.Filled.Close,
            contentDescription = stringResource(R.string.mini_close),
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .tapClickable { onClose() }
                .padding(4.dp)
                .size(14.dp),
        )
    }
}
