@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.youssef.sitara.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Rational
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.youssef.sitara.R
import com.youssef.sitara.data.tube.QualityMode
import com.youssef.sitara.data.tube.ResolvedStream
import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.ui.theme.IosColors
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.tapClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The app's own player: ExoPlayer on the HLS stream the resolver just found.
 *
 * No WebView is involved, so no page script and no ad can run here, and nothing sits on top of
 * the picture except the controls, which hide themselves.
 */
@Composable
fun NativePlayer(
    stream: ResolvedStream,
    title: String,
    startPositionMs: Long,
    initialSpeed: Float,
    onSavePosition: (Long, Long) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onEnded: () -> Unit,
    onBack: () -> Unit,
    onFallback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var quality by remember(stream.masterUrl) { mutableStateOf(-1) } // -1 = Auto
    var speed by remember { mutableStateOf(initialSpeed) }
    var playing by remember { mutableStateOf(true) }
    var positionMs by remember { mutableStateOf(startPositionMs) }
    var durationMs by remember { mutableStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(PlayerPanel.NONE) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var indicator by remember { mutableStateOf<GestureIndicator?>(null) }

    val player = remember(stream.masterUrl) {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(stream.headers["User-Agent"] ?: StreamResolver.USER_AGENT)
            .setDefaultRequestProperties(stream.headers)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(HlsMediaSource.Factory(http))
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF
            }
    }

    fun load(url: String, atMs: Long) {
        player.setMediaItem(
            MediaItem.Builder()
                .setUri(url)
                .setMimeType(MimeTypes.APPLICATION_M3U8)
                .build()
        )
        player.prepare()
        if (atMs > 0) player.seekTo(atMs)
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        load(stream.masterUrl, startPositionMs)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) durationMs = player.duration.coerceAtLeast(0L)
                if (state == Player.STATE_ENDED) {
                    onSavePosition(player.duration.coerceAtLeast(0L), player.duration.coerceAtLeast(0L))
                    onEnded()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onFallback(error.errorCodeName)
            }
        }
        player.addListener(listener)
        onDispose {
            onSavePosition(player.currentPosition, player.duration.coerceAtLeast(0L))
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            if (player.isPlaying) positionMs = player.currentPosition
            delay(500)
        }
    }

    LaunchedEffect(controlsVisible, locked, panel) {
        if (controlsVisible && !locked && panel == PlayerPanel.NONE) {
            delay(2200)
            controlsVisible = false
        }
    }

    // The frame under the finger while the seek bar is dragged. Best effort: an HLS stream that
    // this decoder will not hand a still frame from simply shows the time instead.
    val frames = remember(stream.masterUrl) { Frames(stream.masterUrl, stream.headers) }
    LaunchedEffect(scrubMs) {
        val at = scrubMs
        preview = if (at == null) null else frames.frame(at)
    }
    DisposableEffect(frames) { onDispose { frames.release() } }

    LaunchedEffect(stream, quality) {
        // Auto: let the player adapt. A chosen quality caps what it may pick.
        val variant = if (stream.mode == QualityMode.TRACK) stream.variants.getOrNull(quality) else null
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(variant?.width ?: Int.MAX_VALUE, variant?.height ?: Int.MAX_VALUE)
            .setMaxVideoBitrate(variant?.bandwidth?.toInt() ?: Int.MAX_VALUE)
            .build()
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    this.player = player
                    setBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            onRelease = { view -> view.player = null },
        )

        // Gestures: tap toggles the controls, double tap seeks, a horizontal drag on the right
        // half is volume and on the left half is brightness.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(locked) {
                    if (locked) return@pointerInput
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            val step = 10_000L
                            val forward = offset.x > size.width / 2f
                            val target = (player.currentPosition + if (forward) step else -step)
                                .coerceIn(0L, player.duration.coerceAtLeast(0L))
                            player.seekTo(target)
                            positionMs = target
                            controlsVisible = true
                        },
                    )
                }
                .pointerInput(locked, stream.masterUrl) {
                    if (locked) return@pointerInput
                    var side = 0
                    var startVolume = 0
                    var startBrightness = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            side = if (offset.x > size.width / 2f) 1 else -1
                            startVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                            startBrightness = activity?.window?.attributes?.screenBrightness ?: -1f
                        },
                        onDragEnd = { indicator = null },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val fraction = dragAmount / size.width
                            if (side > 0) {
                                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                val next = (startVolume + (fraction * max * 2)).toInt()
                                    .coerceIn(0, max)
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                indicator = GestureIndicator(
                                    icon = Icons.Filled.Tune,
                                    label = "${(next * 100) / max}%",
                                    volume = true,
                                )
                            } else {
                                val window = activity?.window ?: return@detectHorizontalDragGestures
                                val current = if (startBrightness < 0f) 0.5f else startBrightness
                                val next = (current + fraction * 2).coerceIn(0.05f, 1f)
                                window.attributes = window.attributes.apply { screenBrightness = next }
                                indicator = GestureIndicator(
                                    icon = Icons.Filled.Tune,
                                    label = "${(next * 100).toInt()}%",
                                    volume = false,
                                )
                            }
                        },
                    )
                }
        )

        indicator?.let { badge ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GestureBadge(badge)
            }
        }

        if (locked) {
            Icon(
                imageVector = Icons.Filled.LockOpen,
                contentDescription = stringResource(R.string.player_unlock),
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .tapClickable { locked = false }
                    .padding(12.dp)
                    .size(24.dp)
            )
        }

        if (controlsVisible && !locked) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Icon only, no labels: back, one menu for quality, one for everything else.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayerIcon(Icons.AutoMirrored.Filled.ArrowBack, R.string.back, onClick = onBack)
                    Spacer(Modifier.weight(1f))
                    if (stream.mode != QualityMode.SINGLE) {
                        PlayerIcon(Icons.Filled.Tune, R.string.player_quality) { panel = PlayerPanel.QUALITY }
                    }
                    PlayerIcon(Icons.Filled.MoreVert, R.string.player_more) { panel = PlayerPanel.MORE }
                }

                // One button, in the middle, and nothing else.
                PlayerIcon(
                    icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    description = if (playing) R.string.player_pause else R.string.play,
                    size = 52,
                    modifier = Modifier.align(Alignment.Center),
                ) { if (player.isPlaying) player.pause() else player.play() }

                // One thin line at the bottom: draggable, with the time and a still frame while
                // the finger is on it.
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    preview?.let { bitmap ->
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 8.dp)
                                .height(58.dp)
                                .clip(RoundedCornerShape(6.dp)),
                        )
                    }
                    scrubMs?.let { at ->
                        Text(
                            text = formatTime(at) + " / " + formatTime(durationMs),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontFamily = IosFonts,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .padding(bottom = 4.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .pointerInput(durationMs) {
                                detectTapGestures(onTap = { offset ->
                                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val target = (fraction * durationMs.coerceAtLeast(1L)).toLong()
                                    player.seekTo(target)
                                    positionMs = target
                                })
                            }
                            .pointerInput(durationMs) {
                                fun targetAt(x: Float): Long {
                                    val fraction = (x / size.width.toFloat()).coerceIn(0f, 1f)
                                    return (fraction * durationMs.coerceAtLeast(1L)).toLong()
                                }
                                detectDragGestures(
                                    onDragStart = { offset -> scrubMs = targetAt(offset.x) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        scrubMs = targetAt(change.position.x)
                                    },
                                    onDragEnd = {
                                        scrubMs?.let { at ->
                                            player.seekTo(at)
                                            positionMs = at
                                        }
                                        scrubMs = null
                                    },
                                    onDragCancel = { scrubMs = null },
                                )
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(Color.White.copy(alpha = 0.3f))
                        )
                        val fraction = ((scrubMs ?: positionMs).toFloat() /
                            durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .fillMaxWidth(fraction)
                                .height(2.dp)
                                .background(IosColors.Accent)
                        )
                    }
                }
            }
        }

        when (panel) {
            PlayerPanel.QUALITY -> ChoicePanel(
                title = stringResource(R.string.player_quality),
                options = listOf(stringResource(R.string.player_auto)) + qualityLabels(stream),
                selected = quality + 1,
                onSelect = { index ->
                    quality = index - 1
                    panel = PlayerPanel.NONE
                    // One master per quality needs the chosen master loaded; a single master with
                    // several variants is switched by track and keeps its place.
                    val chosen = stream.qualities.getOrNull(index - 1)
                    if (stream.mode == QualityMode.SOURCE && chosen != null) {
                        load(chosen.url, player.currentPosition)
                    }
                },
                onDismiss = { panel = PlayerPanel.NONE },
            )
            PlayerPanel.MORE -> MorePanel(
                speed = speed,
                onSpeed = { value ->
                    speed = value
                    player.setPlaybackSpeed(value)
                    onSpeedChange(value)
                },
                onSeek = { delta ->
                    val target = (player.currentPosition + delta)
                        .coerceIn(0L, player.duration.coerceAtLeast(0L))
                    player.seekTo(target)
                    positionMs = target
                    panel = PlayerPanel.NONE
                },
                onRotate = {
                    activity?.let { act ->
                        act.requestedOrientation =
                            if (act.resources.configuration.orientation ==
                                android.content.res.Configuration.ORIENTATION_LANDSCAPE
                            ) {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                            }
                    }
                    panel = PlayerPanel.NONE
                },
                onPip = { enterPip(activity); panel = PlayerPanel.NONE },
                onLock = { locked = true; panel = PlayerPanel.NONE },
                onDismiss = { panel = PlayerPanel.NONE },
            )
            PlayerPanel.NONE -> Unit
        }
    }
}

private enum class PlayerPanel { NONE, QUALITY, MORE }

/** What the quality menu offers, in the order the chosen index maps back to. */
private fun qualityLabels(stream: ResolvedStream): List<String> = when (stream.mode) {
    QualityMode.TRACK -> stream.variants.map { it.label }
    QualityMode.SOURCE -> stream.qualities.map { "${it.height}p" }
    QualityMode.SINGLE -> emptyList()
}

private data class GestureIndicator(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: String, val volume: Boolean)

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

@Composable
private fun PlayerIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: Int,
    size: Int = 20,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Icon(
        imageVector = icon,
        contentDescription = stringResource(description),
        tint = Color.White,
        modifier = modifier
            .clip(CircleShape)
            .tapClickable { onClick() }
            .padding(8.dp)
            .size(size.dp),
    )
}

@Composable
private fun GestureBadge(indicator: GestureIndicator) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(indicator.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(indicator.label, color = Color.White, fontSize = 13.sp, fontFamily = IosFonts)
    }
}

@Composable
private fun ChoicePanel(
    title: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .tapClickable { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(IosColors.CardDark)
                .padding(vertical = 10.dp)
                .width(200.dp)
        ) {
            Text(
                text = title,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontFamily = IosFonts,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            options.forEachIndexed { index, option ->
                Text(
                    text = option,
                    color = if (index == selected) IosColors.Accent else Color.White,
                    fontSize = 15.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tapClickable { onSelect(index) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                )
            }
        }
    }
}


/**
 * The second menu: everything that is not the picture, kept off the screen until it is asked
 * for. Icons only.
 */
@Composable
private fun MorePanel(
    speed: Float,
    onSpeed: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onRotate: () -> Unit,
    onPip: () -> Unit,
    onLock: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .tapClickable { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(IosColors.CardDark)
                .padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                SPEEDS.forEach { value ->
                    Text(
                        text = if (value == 1f) "1x" else value.toString() + "x",
                        color = if (value == speed) IosColors.Accent else Color.White,
                        fontSize = 12.sp,
                        fontFamily = IosFonts,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .tapClickable { onSpeed(value) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                PlayerIcon(Icons.Filled.Replay10, R.string.player_back10) { onSeek(-10_000L) }
                PlayerIcon(Icons.Filled.Forward10, R.string.player_forward10) { onSeek(10_000L) }
                PlayerIcon(Icons.Filled.ScreenRotation, R.string.player_rotate) { onRotate() }
                PlayerIcon(Icons.Filled.PictureInPictureAlt, R.string.player_pip) { onPip() }
                PlayerIcon(Icons.Filled.Lock, R.string.player_lock) { onLock() }
            }
        }
    }
}

/** mm:ss, or h:mm:ss past the hour. */
private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun enterPip(activity: Activity?) {
    if (activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    runCatching {
        activity.enterPictureInPictureMode(
            PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Still frames for the seek bar, from the stream itself. A decoder that refuses HLS stills
 * simply yields nothing, and the bar shows the time alone.
 */
private class Frames(private val url: String, private val headers: Map<String, String>) {

    private var retriever: MediaMetadataRetriever? = null
    private var cache: Pair<Int, Bitmap?>? = null

    suspend fun frame(positionMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val second = (positionMs / 1000).toInt()
        cache?.takeIf { it.first == second }?.let { return@withContext it.second }
        val bitmap = runCatching {
            val ret = retriever ?: MediaMetadataRetriever().also {
                it.setDataSource(url, headers)
                retriever = it
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                ret.getScaledFrameAtTime(second * 1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 240, 135)
            } else {
                ret.getFrameAtTime(second * 1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        }.getOrNull()
        cache = second to bitmap
        bitmap
    }

    fun release() {
        runCatching { retriever?.release() }
        retriever = null
        cache = null
    }
}
