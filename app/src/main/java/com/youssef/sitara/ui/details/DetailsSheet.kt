package com.youssef.sitara.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.Formatting
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraButton
import com.youssef.sitara.ui.theme.SitaraChip
import com.youssef.sitara.ui.theme.hueGradient
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The details sheet. Everything on it comes from the catalogue row that was tapped, so opening
 * a video costs no request at all — the only call this app makes for a video is the embed call
 * at the moment of play.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailsSheet(
    video: Video,
    container: AppContainer,
    onPlay: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = sitaraColors()
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var favourite by remember { mutableStateOf(container.library.isFavourite(video.id)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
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
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = video.title,
                color = colors.ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = IosFonts
            )
            val meta = listOfNotNull(
                video.studioName,
                Formatting.duration(video.durationSeconds).takeIf { it.isNotEmpty() },
                if (video.viewCount > 0) stringResource(R.string.views, Formatting.count(video.viewCount)) else null,
                Formatting.date(video.publishedAt).takeIf { it.isNotEmpty() },
            )
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = meta.joinToString("  ·  "),
                    color = colors.mute,
                    fontSize = 13.sp,
                    fontFamily = IosFonts
                )
            }
            if (video.castLine.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = video.castLine,
                    color = colors.ink,
                    fontSize = 14.sp,
                    fontFamily = IosFonts
                )
            }
            if (video.tags.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    video.tags.take(12).forEach { tag ->
                        SitaraChip(text = tag.name, selected = false, onClick = {})
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SitaraButton(
                    text = stringResource(R.string.play),
                    onClick = {
                        // The history entry is written here, at the moment of play, so the
                        // library shows what was actually opened rather than what was browsed.
                        container.library.record(video)
                        onPlay()
                    },
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.height(0.dp))
                Box(
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .clip(CircleShape)
                        .background(colors.fill)
                        .tapClickable {
                            favourite = container.library.toggleFavourite(video)
                        }
                        .padding(14.dp)
                ) {
                    Icon(
                        imageVector = if (favourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = stringResource(R.string.favourite),
                        tint = if (favourite) colors.acc else colors.ink,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.details_provider),
                color = colors.mute,
                fontSize = 11.sp,
                fontFamily = IosFonts
            )
        }
    }
}
