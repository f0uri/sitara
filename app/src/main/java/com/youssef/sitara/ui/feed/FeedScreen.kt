package com.youssef.sitara.ui.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.annotation.DrawableRes
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.compose.AsyncImage
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VolumeOff
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.youssef.sitara.data.tube.ResolvedStream
import com.youssef.sitara.ui.common.CardPreview
import com.youssef.sitara.ui.common.PreviewAudio
import com.youssef.sitara.ui.common.previewAllowed
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.FeedQueue
import com.youssef.sitara.data.feed.FeedTab
import com.youssef.sitara.data.tube.TubeItem
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The feed he asked for: one video per screen, swipe up for the next, two tabs that never mix.
 * Tapping a card opens the app's own player, and the feed's own order becomes the queue the
 * player autoplays through.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    container: AppContainer,
    onOpen: (String) -> Unit,
) {
    val viewModel: FeedViewModel = viewModel(
        factory = viewModelFactory { initializer { FeedViewModel(container) } }
    )
    val state by viewModel.state.collectAsState()
    val colors = sitaraColors()

    LaunchedEffect(Unit) { viewModel.start() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FeedChip(
                text = stringResource(R.string.feed_tab_arabic),
                selected = state.tab == FeedTab.ARABIC,
                iconRes = R.drawable.ic_tab_arabic,
            ) { viewModel.switchTab(FeedTab.ARABIC) }
            FeedChip(
                text = stringResource(R.string.feed_tab_hentai),
                selected = state.tab == FeedTab.HENTAI,
                iconRes = R.drawable.ic_tab_hentai,
            ) { viewModel.switchTab(FeedTab.HENTAI) }
        }

        when {
            state.failed -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.hentai_error),
                    color = colors.mute,
                    fontSize = 14.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .tapClickable { viewModel.refresh() }
                        .padding(16.dp),
                )
            }
            state.items.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.acc, modifier = Modifier.size(28.dp))
            }
            else -> {
                val items = state.items
                val context = LocalContext.current
                var previewKey by remember { mutableStateOf<String?>(null) }
                var previewStream by remember { mutableStateOf<ResolvedStream?>(null) }
                var unmuted by remember { mutableStateOf(PreviewAudio.unmuted) }
                LaunchedEffect(previewKey) {
                    previewStream = null
                    val key = previewKey ?: return@LaunchedEffect
                    if (!previewAllowed(context, container.settings)) return@LaunchedEffect
                    previewStream = runCatching { container.tube.resolve(key) }.getOrNull()
                }
                LaunchedEffect(items) {
                    FeedQueue.set(
                        refs = items.map { FeedQueue.refForTube(it.pageUrl) },
                        related = items.map {
                            FeedQueue.video(
                                ref = FeedQueue.refForTube(it.pageUrl),
                                title = it.title,
                                thumbnail = it.thumbnail,
                                durationSeconds = it.durationSeconds,
                                studio = null,
                            )
                        },
                    )
                }
                val gridState = rememberLazyGridState()
                LaunchedEffect(gridState.isScrollInProgress) {
                    if (gridState.isScrollInProgress) {
                        previewKey = null
                        previewStream = null
                    }
                }
                LaunchedEffect(gridState, items.size, state.exhausted) {
                    snapshotFlow {
                        gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    }.collect { last ->
                        if (items.isNotEmpty() && last >= items.size - 6) viewModel.loadMore()
                    }
                }
                androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                    isRefreshing = state.loading && items.isNotEmpty(),
                    onRefresh = { viewModel.advance() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(items, key = { it.pageUrl }) { item ->
                        GridTubeCard(
                            item = item,
                            previewing = previewKey == item.pageUrl,
                            stream = if (previewKey == item.pageUrl) previewStream else null,
                            unmuted = unmuted,
                            onPreviewStart = {
                                previewKey = item.pageUrl
                            },
                            onPreviewEnd = {
                                if (previewKey == item.pageUrl) {
                                    previewKey = null
                                    previewStream = null
                                }
                            },
                            onToggleSound = {
                                unmuted = !unmuted
                                PreviewAudio.unmuted = unmuted
                            },
                            onClick = { onOpen(item.pageUrl) },
                        )
                    }
                    if (state.exhausted && items.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = stringResource(R.string.list_end),
                                color = colors.mute,
                                fontSize = 12.sp,
                                fontFamily = IosFonts,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                    if (!state.exhausted && items.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    color = colors.acc,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun FeedChip(
    text: String,
    selected: Boolean,
    @DrawableRes iconRes: Int? = null,
    onClick: () -> Unit,
) {
    val colors = sitaraColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.acc else colors.fill)
            .tapClickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = if (selected) colors.on else colors.ink,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            color = if (selected) colors.on else colors.ink,
            fontSize = 14.sp,
            fontFamily = IosFonts,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** One screen of the feed: the frame, the title, the runtime, and a play button. */
@Composable
private fun FeedPage(item: TubeItem, onOpen: () -> Unit) {
    val colors = sitaraColors()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .tapClickable { onOpen() },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.fill),
            ) {
                AsyncImage(
                    model = item.thumbnail,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.player_play),
                    tint = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f))
                        .padding(14.dp),
                )
                if (item.durationSeconds > 0) {
                    Text(
                        text = "${item.durationSeconds / 60}:${(item.durationSeconds % 60).toString().padStart(2, '0')}",
                        color = androidx.compose.ui.graphics.Color.White,
                        fontSize = 11.sp,
                        fontFamily = IosFonts,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = item.title,
                color = colors.ink,
                fontSize = 15.sp,
                fontFamily = IosFonts,
                fontWeight = FontWeight.Medium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}

/** One cell of the section grid: frame, runtime, two lines of title. */
@Composable
private fun GridTubeCard(
    item: TubeItem,
    previewing: Boolean,
    stream: ResolvedStream?,
    unmuted: Boolean,
    onPreviewStart: () -> Unit,
    onPreviewEnd: () -> Unit,
    onToggleSound: () -> Unit,
    onClick: () -> Unit,
) {
    val colors = sitaraColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .pointerInput(item.pageUrl) {
                detectTapGestures(
                    onLongPress = { onPreviewStart() },
                    onPress = {
                        tryAwaitRelease()
                        onPreviewEnd()
                    },
                    onTap = { onClick() },
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.fill),
        ) {
            if (previewing && stream != null) {
                CardPreview(stream = stream, unmuted = unmuted, modifier = Modifier.fillMaxSize())
            } else {
                AsyncImage(
                    model = item.thumbnail,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (previewing && stream != null) {
                Icon(
                    imageVector = if (unmuted) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                    contentDescription = stringResource(R.string.preview_sound),
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .tapClickable { onToggleSound() }
                        .padding(4.dp)
                        .size(14.dp),
                )
            }
            if (item.durationSeconds > 0 && !previewing) {
                Text(
                    text = com.youssef.sitara.ui.common.clockOf(item.durationSeconds),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xB3000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Text(
            text = item.title,
            color = colors.ink,
            fontSize = 11.sp,
            fontFamily = IosFonts,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
