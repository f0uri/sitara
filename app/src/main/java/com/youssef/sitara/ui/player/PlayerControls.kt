package com.youssef.sitara.ui.player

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.sitara.R
import com.youssef.sitara.ui.theme.IosColors
import com.youssef.sitara.ui.theme.IosFonts

/**
 * The player's controls, written to the spec: one button component, measured sizes, white on
 * video, and no scrim except the two pills.
 */

/** A tap that does not steal the drag gestures underneath it. */
fun Modifier.playerTap(onTap: () -> Unit): Modifier = this.pointerInput(onTap) {
    detectTapGestures(onTap = { onTap() })
}

/** 24dp icon in a 40dp circle: the one button every bar uses. */
@Composable
fun PlayerCircleButton(
    icon: ImageVector,
    contentDescription: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Int = 40,
    iconSize: Int = 24,
    tint: Color = Color.White,
) {
    Icon(
        imageVector = icon,
        contentDescription = stringResource(contentDescription),
        tint = tint,
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .playerTap(onClick)
            .padding(((size - iconSize) / 2).dp)
            .size(iconSize.dp),
    )
}

/**
 * The seek bar: 24dp touch area, 4dp track, 16dp thumb, and a layout direction forced to
 * left-to-right so a progress bar still runs left to right in an Arabic screen.
 */
@Composable
fun PlayerSeekBar(
    positionMs: Long,
    durationMs: Long,
    scrubMs: Long?,
    onScrubStart: (Long) -> Unit,
    onScrub: (Long) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = durationMs.coerceAtLeast(1L)
    val shown = (scrubMs ?: positionMs).coerceIn(0L, total)
    val fraction = (shown.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(24.dp)
                .pointerInput(total) {
                    fun at(x: Float): Long =
                        ((x / size.width.toFloat()).coerceIn(0f, 1f) * total).toLong()
                    detectTapGestures(onTap = { offset ->
                        onScrubStart(at(offset.x))
                        onScrubEnd()
                    })
                }
                .pointerInput(total) {
                    fun at(x: Float): Long =
                        ((x / size.width.toFloat()).coerceIn(0f, 1f) * total).toLong()
                    detectDragGestures(
                        onDragStart = { offset -> onScrubStart(at(offset.x)) },
                        onDrag = { change, _ ->
                            change.consume()
                            onScrub(at(change.position.x))
                        },
                        onDragEnd = { onScrubEnd() },
                        onDragCancel = { onScrubEnd() },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.5f))
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(IosColors.Accent)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .size(if (scrubMs != null) 22.dp else 16.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}

/** The pill over the bars: the time, or the remaining time after a tap. */
@Composable
fun TimePill(
    positionMs: Long,
    durationMs: Long,
    showRemaining: Boolean,
    onClick: () -> Unit,
) {
    val position = (positionMs / 1000).coerceAtLeast(0)
    val duration = (durationMs / 1000).coerceAtLeast(0)
    val text = if (showRemaining) {
        "-" + clock(duration - position) + " / " + clock(duration)
    } else {
        clock(position) + " / " + clock(duration)
    }
    Text(
        text = text,
        color = Color.White,
        fontSize = 13.sp,
        fontFamily = IosFonts,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.3f))
            .playerTap(onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** Centred text feedback: the scrub amount and the position it lands on. */
@Composable
fun PlayerInfo(text: String, sub: String?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = IosFonts,
        )
        if (sub != null) {
            Text(text = sub, color = Color.White, fontSize = 14.sp, fontFamily = IosFonts)
        }
    }
}

/** The circle that ripples on the tapped side, with the step inside it. */
@Composable
fun DoubleTapIndicator(forward: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth(0.5f),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
        ) {
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = if (forward) Icons.Filled.FastForward else Icons.Filled.FastRewind,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = stringResource(R.string.player_seconds_10),
                color = Color.White,
                fontSize = 12.sp,
                fontFamily = IosFonts,
            )
            Spacer(Modifier.weight(1f))
        }
    }
}

/** The brightness or volume column, 32dp wide, fading a second after the finger lifts. */
@Composable
fun VerticalPill(
    percent: Int,
    icon: ImageVector,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Column(
            modifier = Modifier
                .width(32.dp)
                .heightIn(max = 220.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text = "$percent", color = Color.White, fontSize = 11.sp, fontFamily = IosFonts)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(120.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.5f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight((percent / 100f).coerceIn(0f, 1f))
                        .align(Alignment.BottomCenter)
                        .background(Color.White)
                )
            }
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

/** The shell every menu uses: a 16dp surface that slides up from the bottom. */
@Composable
fun MenuShell(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .playerTap(onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.45f),
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 20.sp,
                    fontFamily = IosFonts,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                )
                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                    Column { content() }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** One row of a list menu. */
@Composable
fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .playerTap(onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontFamily = IosFonts,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** mm:ss, or h:mm:ss past the hour. */
fun clock(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/** How a scrub amount reads: +00:10 or -00:10. */
fun seekLabel(deltaMs: Long): String {
    val sign = if (deltaMs < 0) "-" else "+"
    val total = kotlin.math.abs(deltaMs) / 1000
    return sign + "%02d:%02d".format(total / 60, total % 60)
}
