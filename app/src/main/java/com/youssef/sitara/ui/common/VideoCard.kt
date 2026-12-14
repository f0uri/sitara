package com.youssef.sitara.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.youssef.sitara.R
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.Formatting
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.hueGradient
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The one catalogue card: the sukun card with the poster turned on its side. A 16:9 frame in
 * a 20dp rounded card, same shadow, a duration pill at the bottom end, the title under the
 * frame and the studio under that. Landscape because these thumbnails are landscape; the
 * frame follows the picture and everything else is the same design.
 */
@Composable
fun VideoCard(
    video: Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp? = null,
) {
    val colors = sitaraColors()
    val context = LocalContext.current
    val duration = Formatting.duration(video.durationSeconds)

    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .shadow(10.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
            .tapClickable { onClick() }
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(15.dp))
                .background(hueGradient(video.title))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(video.thumbnail)
                    .crossfade(true)
                    .build(),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            val quality = video.resolution.trim()
            if (quality.isNotEmpty()) {
                // One accent badge, top right: the only coloured thing on the card.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.acc)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = quality,
                        color = colors.on,
                        fontSize = 10.sp,
                        fontFamily = IosFonts,
                    )
                }
            }
            if (duration.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color(0x8C000000))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = duration,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontFamily = IosFonts
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = video.title,
            color = colors.ink,
            fontSize = 13.sp,
            fontFamily = IosFonts,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        // One secondary line and nothing else: the channel, then the view count.
        val views = if (video.viewCount > 0) {
            stringResource(R.string.views, compactCount(video.viewCount))
        } else {
            ""
        }
        val meta = listOfNotNull(
            video.studioName?.takeIf { it.isNotBlank() },
            views.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                color = colors.mute,
                fontSize = 11.sp,
                fontFamily = IosFonts,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
            )
        }
    }
}

/** 1200000 becomes 1.2M, 45000 becomes 45.0K: short enough for one line. */
private fun compactCount(value: Int): String = when {
    value >= 1_000_000 -> "%.1fM".format(value / 1_000_000f)
    value >= 1_000 -> "%.1fK".format(value / 1_000f)
    else -> value.toString()
}

/**
 * The three-column card: same frame and pill as the wide card, without the outer card shell,
 * because at a third of the screen the shell costs more room than it gives.
 */
@Composable
fun CompactVideoCard(
    video: Video,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = sitaraColors()
    val context = LocalContext.current
    val duration = Formatting.duration(video.durationSeconds)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .tapClickable { onClick() },
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(hueGradient(video.title))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(video.thumbnail)
                    .crossfade(true)
                    .build(),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (duration.isNotEmpty()) {
                Text(
                    text = duration,
                    color = Color.White,
                    fontSize = 9.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xB3000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Text(
            text = video.title,
            color = colors.ink,
            fontSize = 11.sp,
            fontFamily = IosFonts,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val meta = listOfNotNull(
            video.studioName?.takeIf { it.isNotBlank() },
            video.viewCount.takeIf { it > 0 }?.let { Formatting.count(it) },
        ).joinToString(" · ")
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                color = colors.mute,
                fontSize = 10.sp,
                fontFamily = IosFonts,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
