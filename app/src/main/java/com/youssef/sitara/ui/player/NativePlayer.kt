@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.youssef.sitara.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Build
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.ui.text.style.TextAlign
import com.youssef.sitara.R
import com.youssef.sitara.data.tube.ResolvedStream
import com.youssef.sitara.data.tube.StreamResolver
import com.youssef.sitara.ui.theme.IosColors
import com.youssef.sitara.ui.theme.IosFonts
import kotlinx.coroutines.delay

/**
 * The app's own player: ExoPlayer on the HLS stream the resolver just found, with the control
 * system from player-screen-spec.md — three layers over the picture, a four-second hide timer
 * that only runs while playing, the full gesture map, and menus that slide in from the bottom.
 *
 * No WebView, no page script, no ads: nothing but the decoder sits between the stream and the
 * screen.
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
    hasNext: Boolean,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var controlsVisible by remember { mutableStateOf(true) }
    /** Fullscreen, the open menu and the lock, in one state machine that back unwinds. */
    var view by remember { mutableStateOf(PlayerViewState()) }
    var playing by remember { mutableStateOf(true) }
    var positionMs by remember { mutableStateOf(startPositionMs) }
    var durationMs by remember { mutableStateOf(0L) }
    var buffering by remember { mutableStateOf(true) }
    var firstFrame by remember { mutableStateOf(false) }
    /** True when the player says it is ready but has never painted a frame. That is a black
     *  screen with no error, so it gets said out loud instead. */
    var noFrame by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(initialSpeed) }
    var showRemaining by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(PlayerMenu.NONE) }
    var error by remember { mutableStateOf<String?>(null) }

    var scrubMs by remember { mutableStateOf<Long?>(null) }
    var seekDelta by remember { mutableStateOf(0L) }
    var pillPercent by remember { mutableStateOf(0) }
    var pillIcon by remember { mutableStateOf(PillKind.NONE) }
    var doubleTapSide by remember { mutableStateOf(0) }
    var doubleTapTarget by remember { mutableStateOf<Long?>(null) }

    var ladder by remember { mutableStateOf<List<QualityRow>>(emptyList()) }
    var selectedQuality by remember { mutableStateOf(-1) }
    var aspect by remember { mutableStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var loop by remember { mutableStateOf(false) }

    val headers = stream.headers
    val player = remember(stream.masterUrl) {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(headers["User-Agent"] ?: StreamResolver.USER_AGENT)
            .setDefaultRequestProperties(headers)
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
            MediaItem.Builder().setUri(url).setMimeType(MimeTypes.APPLICATION_M3U8).build()
        )
        player.prepare()
        if (atMs > 0) player.seekTo(atMs)
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        load(stream.masterUrl, startPositionMs)
        player.setPlaybackSpeed(speed)
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) durationMs = player.duration.coerceAtLeast(0L)
                if (state == Player.STATE_ENDED) {
                    onSavePosition(player.duration.coerceAtLeast(0L), player.duration.coerceAtLeast(0L))
                    onEnded()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onTracksChanged(tracks: Tracks) {
                ladder = qualityLadder(tracks)
            }

            override fun onRenderedFirstFrame() {
                firstFrame = true
            }

            override fun onPlayerError(playbackError: PlaybackException) {
                error = playbackError.errorCodeName
            }
        }
        player.addListener(listener)
        onDispose {
            onSavePosition(player.currentPosition, player.duration.coerceAtLeast(0L))
            player.removeListener(listener)
            player.release()
            // Never leave the app rotated or without its bars, however the screen is left.
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(player) {
        while (true) {
            if (player.isPlaying) positionMs = player.currentPosition
            delay(500)
        }
    }

    // The timer only runs while the picture is moving: a paused video keeps its controls up.
    LaunchedEffect(controlsVisible, playing, view.locked, menu) {
        if (controlsVisible && playing && !view.locked && menu == PlayerMenu.NONE) {
            delay(4_000)
            controlsVisible = false
        }
    }

    // The system bars are only ever hidden in fullscreen, and they always come back when it
    // ends: that is the half of the old bug that left the phone without its bars.
    LaunchedEffect(controlsVisible, view.fullscreen, view.locked) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (view.fullscreen && !controlsVisible && !view.locked) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** Leaving fullscreen always releases the rotation lock and puts the bars back. */
    fun leaveFullscreen() {
        view = view.exitFullscreen()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        controlsVisible = true
        activity?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    fun enterFullscreen() {
        view = view.enterFullscreen()
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        controlsVisible = true
    }

    // Back is handled here, above every other layer, so it works with the controls hidden, with
    // a menu open, and on a locked screen.
    BackHandler {
        val (next, action) = view.onBack()
        view = next
        when (action) {
            BackAction.CLOSE_MENU -> {
                menu = PlayerMenu.NONE
                controlsVisible = true
            }
            BackAction.EXIT_FULLSCREEN -> leaveFullscreen()
            BackAction.UNLOCK -> controlsVisible = true
            BackAction.LEAVE_PLAYER -> onBack()
        }
    }

    LaunchedEffect(doubleTapTarget) {
        if (doubleTapTarget != null) {
            delay(750)
            doubleTapTarget = null
            doubleTapSide = 0
        }
    }

    LaunchedEffect(pillIcon) {
        if (pillIcon != PillKind.NONE) {
            delay(1_000)
            pillIcon = PillKind.NONE
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = aspect
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    setBackgroundColor(android.graphics.Color.BLACK)
                    this.player = player
                }
            },
            update = { view -> view.resizeMode = aspect },
            onRelease = { view -> view.player = null },
        )

        if (buffering) {
            CircularProgressIndicator(
                color = IosColors.Accent,
                strokeWidth = 3.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp),
            )
        }
        if (!firstFrame) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black))
        }

        // A player that reaches ready but never paints a frame looks exactly like a bug: black,
        // no spinner, no error. After twelve seconds we stop pretending and say so.
        LaunchedEffect(stream.masterUrl) {
            noFrame = false
            kotlinx.coroutines.delay(12_000)
            noFrame = !firstFrame
            if (noFrame) {
                // The app's own log only: which variant and which codec, so the next report says
                // whether it was the decoder or the transfer.
                val format = player.currentTracks.groups
                    .firstOrNull { it.type == C.TRACK_TYPE_VIDEO }
                    ?.let { group -> if (group.length > 0) group.getTrackFormat(0) else null }
                android.util.Log.w(
                    "SitaraPlayer",
                    "no first frame after 12s: site=" + stream.site.id +
                        " codec=" + (format?.sampleMimeType ?: "none") +
                        " size=" + (format?.width ?: 0) + "x" + (format?.height ?: 0) +
                        " state=" + player.playbackState +
                        " error=" + (error ?: "none"),
                )
            }
        }
        if (noFrame && !firstFrame) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.player_stuck),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontFamily = IosFonts,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.player_stuck_other),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(IosColors.Accent)
                        .playerTap { onFallback("no_first_frame") }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }

        // ---- gestures over the picture ------------------------------------------------
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(view.locked, menu) {
                    if (view.locked || menu != PlayerMenu.NONE) return@pointerInput
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            val fraction = offset.x / size.width.toFloat()
                            val base = doubleTapTarget ?: player.currentPosition
                            val total = player.duration.coerceAtLeast(0L)
                            when {
                                fraction < 0.35f -> {
                                    doubleTapSide = -1
                                    val target = (base - SEEK_STEP_MS).coerceAtLeast(0L)
                                    player.seekTo(target)
                                    positionMs = target
                                    doubleTapTarget = target
                                }
                                fraction > 0.65f -> {
                                    doubleTapSide = 1
                                    val target = (base + SEEK_STEP_MS).coerceAtMost(total)
                                    player.seekTo(target)
                                    positionMs = target
                                    doubleTapTarget = target
                                }
                                else -> {
                                    if (player.isPlaying) player.pause() else player.play()
                                }
                            }
                            controlsVisible = false
                        },
                    )
                }
                .pointerInput(view.locked, menu) {
                    if (view.locked || menu != PlayerMenu.NONE) return@pointerInput
                    var horizontal = false
                    var decided = false
                    var startX = 0f
                    var startY = 0f
                    var startPosition = 0L
                    var startVolume = 0
                    var startBrightness = 0.5f
                    var right = false
                    // 1 = the bottom edge (swipe up to go fullscreen), -1 = the top edge (swipe
                    // down to come back). The middle keeps brightness and volume.
                    var edgeZone = 0
                    var edgeSwipe = false
                    var lastY = 0f
                    detectDragGestures(
                        onDragStart = { offset ->
                            decided = false
                            horizontal = false
                            startX = offset.x
                            startY = offset.y
                            lastY = offset.y
                            edgeSwipe = false
                            edgeZone = when {
                                offset.y > size.height * 0.85f -> 1
                                offset.y < size.height * 0.15f -> -1
                                else -> 0
                            }
                            right = offset.x > size.width / 2f
                            startPosition = player.currentPosition
                            startVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                            startBrightness = activity?.window?.attributes?.screenBrightness
                                ?.takeIf { it >= 0f } ?: 0.5f
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            lastY = change.position.y
                            if (!decided && edgeZone != 0) {
                                val dyTotal = startY - change.position.y
                                if (kotlin.math.abs(dyTotal) > kotlin.math.abs(change.position.x - startX) &&
                                    kotlin.math.abs(dyTotal) > 24f
                                ) {
                                    decided = true
                                    edgeSwipe = true
                                }
                            }
                            if (!decided) {
                                decided = true
                                horizontal = kotlin.math.abs(change.position.x - startX) >
                                    kotlin.math.abs(change.position.y - startY)
                            }
                            if (horizontal) {
                                val delta = ((change.position.x - startX) * SCRUB_MS_PER_DP).toLong()
                                val total = player.duration.coerceAtLeast(0L)
                                val target = (startPosition + delta).coerceIn(0L, total)
                                scrubMs = target
                                seekDelta = delta
                            } else if (!edgeSwipe) {
                                val dy = startY - change.position.y
                                if (right) {
                                    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    val steps = (dy / size.height * max * 2).toInt()
                                    val next = (startVolume + steps).coerceIn(0, max)
                                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    pillPercent = if (max > 0) (next * 100) / max else 0
                                    pillIcon = PillKind.VOLUME
                                } else {
                                    val next = (startBrightness + dy / size.height * 2f)
                                        .coerceIn(0.05f, 1f)
                                    activity?.window?.let { window ->
                                        window.attributes = window.attributes.apply {
                                            screenBrightness = next
                                        }
                                    }
                                    pillPercent = (next * 100).toInt()
                                    pillIcon = PillKind.BRIGHTNESS
                                }
                            }
                        },
                        onDragEnd = {
                            if (edgeSwipe) {
                                val dy = startY - lastY
                                if (edgeZone == 1 && dy > 56f) {
                                    enterFullscreen()
                                } else if (edgeZone == -1 && dy < -56f && view.fullscreen) {
                                    leaveFullscreen()
                                }
                                edgeSwipe = false
                            }
                            if (horizontal) {
                                scrubMs?.let { target ->
                                    player.seekTo(target)
                                    positionMs = target
                                }
                                scrubMs = null
                            }
                        },
                        onDragCancel = {
                            scrubMs = null
                        },
                    )
                }
        )

        if (doubleTapSide != 0 && scrubMs == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = if (doubleTapSide < 0) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                DoubleTapIndicator(forward = doubleTapSide > 0)
            }
        }

        if (pillIcon != PillKind.NONE) {
            Box(modifier = Modifier.fillMaxSize()) {
                VerticalPill(
                    percent = pillPercent,
                    icon = if (pillIcon == PillKind.VOLUME) Icons.Filled.VolumeUp else Icons.Filled.WbSunny,
                    visible = true,
                    modifier = Modifier
                        .align(
                            if (pillIcon == PillKind.VOLUME) Alignment.CenterEnd else Alignment.CenterStart
                        )
                        .padding(horizontal = 24.dp),
                )
            }
        }

        if (scrubMs != null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                PlayerInfo(
                    text = seekLabel(seekDelta),
                    sub = "[" + clock((scrubMs ?: 0L) / 1000) + "]",
                )
            }
        }

        if (view.locked) {
            PlayerCircleButton(
                icon = Icons.Filled.LockOpen,
                contentDescription = R.string.player_unlock,
                onClick = {
                    view = view.unlock()
                    controlsVisible = true
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(16.dp),
            )
        }

        // ---- the three layers ---------------------------------------------------------
        AnimatedVisibility(
            visible = controlsVisible && !view.locked,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PlayerCircleButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = R.string.back,
                        onClick = onBack,
                    )
                    Text(
                        text = displayTitle(title),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = IosFonts,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ladder.isNotEmpty()) {
                            PlayerCircleButton(
                                icon = Icons.Filled.Tune,
                                contentDescription = R.string.player_quality,
                                onClick = {
                                    menu = PlayerMenu.QUALITY
                                    view = view.openMenu()
                                    controlsVisible = false
                                },
                            )
                        }
                        PlayerCircleButton(
                            icon = Icons.Filled.MoreVert,
                            contentDescription = R.string.player_more,
                            onClick = {
                                menu = PlayerMenu.MORE
                                view = view.openMenu()
                                controlsVisible = false
                            },
                        )
                    }
                }

                PlayerCircleButton(
                    icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (playing) R.string.player_pause else R.string.player_play,
                    onClick = { if (player.isPlaying) player.pause() else player.play() },
                    size = 64,
                    iconSize = 48,
                    modifier = Modifier.align(Alignment.Center),
                )

Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Times and the scrubber, then the row of buttons.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = clock((scrubMs ?: positionMs) / 1000),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontFamily = IosFonts,
                        )
                        PlayerSeekBar(
                            positionMs = positionMs,
                            durationMs = durationMs,
                            scrubMs = scrubMs,
                            onScrubStart = { target ->
                                scrubMs = target
                                seekDelta = target - player.currentPosition
                            },
                            onScrub = { target ->
                                scrubMs = target
                                seekDelta = target - player.currentPosition
                            },
                            onScrubEnd = {
                                scrubMs?.let { target ->
                                    player.seekTo(target)
                                    positionMs = target
                                }
                                scrubMs = null
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (showRemaining) {
                                "-" + clock(
                                    (durationMs - (scrubMs ?: positionMs)).coerceAtLeast(0L) / 1000
                                )
                            } else {
                                clock(durationMs / 1000)
                            },
                            color = Color.White,
                            fontSize = 11.sp,
                            fontFamily = IosFonts,
                            modifier = Modifier.playerTap { showRemaining = !showRemaining },
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerCircleButton(
                            icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) R.string.player_pause else R.string.player_play,
                            onClick = { if (player.isPlaying) player.pause() else player.play() },
                        )
                        PlayerCircleButton(
                            icon = Icons.Filled.SkipNext,
                            contentDescription = R.string.player_next,
                            onClick = onNext,
                            tint = if (hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                        )
                        Spacer(Modifier.weight(1f))
                        PlayerCircleButton(
                            icon = if (view.fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = R.string.player_fullscreen,
                            onClick = {
                                if (view.fullscreen) leaveFullscreen() else enterFullscreen()
                            },
                        )
                        PlayerCircleButton(
                            icon = Icons.Filled.Settings,
                            contentDescription = R.string.player_settings,
                            onClick = {
                                menu = PlayerMenu.GEAR
                                view = view.openMenu()
                                controlsVisible = false
                            },
                        )
                    }
                }
            }
        }

        // ---- menus --------------------------------------------------------------------
        when (menu) {
            PlayerMenu.QUALITY -> MenuShell(
                title = stringResource(R.string.player_quality),
                onDismiss = {
                    menu = PlayerMenu.NONE
                    view = view.closeMenu()
                    controlsVisible = true
                },
            ) {
                RadioRow(
                    text = stringResource(R.string.player_auto),
                    selected = selectedQuality < 0,
                    onClick = {
                        selectedQuality = -1
                        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                            .setMaxVideoSize(Int.MAX_VALUE, Int.MAX_VALUE)
                            .setMaxVideoBitrate(Int.MAX_VALUE)
                            .build()
                        menu = PlayerMenu.NONE
                        controlsVisible = true
                    },
                )
                ladder.forEachIndexed { index, row ->
                    RadioRow(
                        text = row.label,
                        selected = selectedQuality == index,
                        onClick = {
                            selectedQuality = index
                            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                .addOverride(
                                    TrackSelectionOverride(row.group.mediaTrackGroup, row.trackIndex)
                                )
                                .build()
                            menu = PlayerMenu.NONE
                            controlsVisible = true
                        },
                    )
                }
            }
            PlayerMenu.SPEED -> MenuShell(
                title = stringResource(R.string.player_speed),
                onDismiss = {
                    menu = PlayerMenu.NONE
                    view = view.closeMenu()
                    controlsVisible = true
                },
            ) {
                SPEEDS.forEach { value ->
                    RadioRow(
                        text = if (value == 1f) "1x" else value.toString() + "x",
                        selected = value == speed,
                        onClick = {
                            speed = value
                            player.setPlaybackSpeed(value)
                            onSpeedChange(value)
                            menu = PlayerMenu.NONE
                            controlsVisible = true
                        },
                    )
                }
            }
            PlayerMenu.GEAR -> MenuShell(
                title = stringResource(R.string.player_settings),
                onDismiss = {
                    menu = PlayerMenu.NONE
                    view = view.closeMenu()
                    controlsVisible = true
                },
            ) {
                if (ladder.isNotEmpty()) {
                    RadioRow(
                        text = stringResource(R.string.player_quality),
                        selected = false,
                        onClick = { menu = PlayerMenu.QUALITY },
                    )
                }
                RadioRow(
                    text = stringResource(R.string.player_speed) + " · " +
                        (if (speed == 1f) "1x" else speed.toString() + "x"),
                    selected = false,
                    onClick = { menu = PlayerMenu.SPEED },
                )
                RadioRow(
                    text = stringResource(R.string.player_loop) + " · " +
                        stringResource(if (loop) R.string.player_on else R.string.player_off),
                    selected = loop,
                    onClick = {
                        loop = !loop
                        player.repeatMode = if (loop) {
                            Player.REPEAT_MODE_ONE
                        } else {
                            Player.REPEAT_MODE_OFF
                        }
                        menu = PlayerMenu.NONE
                        view = view.closeMenu()
                        controlsVisible = true
                    },
                )
            }
            PlayerMenu.MORE -> MenuShell(
                title = stringResource(R.string.player_more),
                onDismiss = {
                    menu = PlayerMenu.NONE
                    view = view.closeMenu()
                    controlsVisible = true
                },
            ) {
                RadioRow(
                    text = stringResource(R.string.player_lock),
                    selected = false,
                    onClick = {
                        view = view.lock()
                        menu = PlayerMenu.NONE
                        controlsVisible = false
                    },
                )
                RadioRow(
                    text = stringResource(R.string.player_pip),
                    selected = false,
                    onClick = {
                        menu = PlayerMenu.NONE
                        view = view.closeMenu()
                        controlsVisible = true
                        enterPip(activity)
                    },
                )
                RadioRow(
                    text = stringResource(R.string.player_rotate),
                    selected = false,
                    onClick = {
                        menu = PlayerMenu.NONE
                        view = view.closeMenu()
                        controlsVisible = true
                        if (view.fullscreen) leaveFullscreen() else enterFullscreen()
                    },
                )
                RadioRow(
                    text = stringResource(R.string.player_aspect) + " · " + aspectLabel(aspect),
                    selected = false,
                    onClick = {
                        aspect = nextAspect(aspect)
                        menu = PlayerMenu.NONE
                        controlsVisible = true
                    },
                )
                SPEEDS.forEach { value ->
                    RadioRow(
                        text = if (value == 1f) "1x" else value.toString() + "x",
                        selected = value == speed,
                        onClick = {
                            speed = value
                            player.setPlaybackSpeed(value)
                            onSpeedChange(value)
                            menu = PlayerMenu.NONE
                            controlsVisible = true
                        },
                    )
                }
            }
            PlayerMenu.NONE -> Unit
        }

        error?.let { code ->
            AlertDialog(
                onDismissRequest = { },
                title = { Text(stringResource(R.string.player_error_title), fontFamily = IosFonts) },
                text = { Text(code, fontFamily = IosFonts) },
                confirmButton = {
                    if (hasNext) {
                        TextButton(onClick = {
                            error = null
                            onEnded()
                        }) { Text(stringResource(R.string.player_error_next), fontFamily = IosFonts) }
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        error = null
                        onBack()
                    }) { Text(stringResource(R.string.player_error_exit), fontFamily = IosFonts) }
                },
            )
        }
    }
}

private enum class PlayerMenu { NONE, QUALITY, SPEED, GEAR, MORE }

private enum class PillKind { NONE, VOLUME, BRIGHTNESS }

private data class QualityRow(
    val label: String,
    val group: Tracks.Group,
    val trackIndex: Int,
    val height: Int,
)

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private const val SEEK_STEP_MS = 10_000L

/** 50 ms per dp of travel, from the spec's 0.5 sensitivity. */
private const val SCRUB_MS_PER_DP = 50f

/** The video variants the player currently reports, largest first, with a label per track. */
private fun qualityLadder(tracks: Tracks): List<QualityRow> =
    tracks.groups
        .filter { it.type == C.TRACK_TYPE_VIDEO }
        .flatMap { group ->
            (0 until group.length).mapNotNull { index ->
                if (!group.isTrackSupported(index)) return@mapNotNull null
                val format = group.getTrackFormat(index)
                val height = format.height
                QualityRow(
                    label = if (height > 0) "${height}p" else (format.id ?: "track"),
                    group = group,
                    trackIndex = index,
                    height = height,
                )
            }
        }
        .sortedByDescending { it.height }

private fun displayTitle(title: String): String {
    val base = title.ifBlank { "" }
    // A zero-width space after each dot keeps a dotted name from being one unbreakable word.
    return base.replace(".", ".\u200B")
}

private fun aspectLabel(mode: Int): String = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
    else -> "Fit"
}

private fun nextAspect(mode: Int): Int = when (mode) {
    AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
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
