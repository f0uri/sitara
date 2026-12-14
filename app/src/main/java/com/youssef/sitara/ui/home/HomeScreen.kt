package com.youssef.sitara.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.youssef.sitara.ui.common.CompactVideoCard
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.runtime.snapshotFlow
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.FeedQueue
import com.youssef.sitara.ui.common.VideoPageCard
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraChip
import com.youssef.sitara.ui.theme.SitaraErrorState
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The home, vertical like the feed: one video per screen, swipe up for the next, a fixed header
 * with the category strip, and rows that change on their own about once a minute.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onOpen: (Long) -> Unit,
    onSearch: () -> Unit,
    onCategory: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val viewModel: HomeViewModel = viewModel(
        factory = viewModelFactory { initializer { HomeViewModel(container) } }
    )
    val state by viewModel.state.collectAsState()
    LaunchedEffect(Unit) { viewModel.onEnter() }

    // Refreshes quietly when the app comes back, and stops the rotation while it is away.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.refresh()
                Lifecycle.Event.ON_PAUSE -> Unit
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val colors = sitaraColors()
    var confirmed by remember { mutableStateOf(false) }
    var wasRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(state.refreshing) {
        if (wasRefreshing && !state.refreshing) {
            confirmed = true
            kotlinx.coroutines.delay(1400)
            confirmed = false
        }
        wasRefreshing = state.refreshing
    }

    // One source's order, kept as it came, growing a page at a time.
    val items = state.items

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = colors.ink,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = IosFonts,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.tab_browse),
                    tint = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .tapClickable { onSearch() }
                        .padding(10.dp)
                        .size(24.dp),
                )
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    tint = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .tapClickable { onSettings() }
                        .padding(10.dp)
                        .size(24.dp),
                )
            }

            state.updateVersion?.let { version ->
                Text(
                    text = stringResource(R.string.update_available, version),
                    color = colors.acc,
                    fontSize = 13.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(CircleShape)
                        .tapClickable { onSettings() }
                        .padding(vertical = 4.dp),
                )
            }

            if (state.rows.categories.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.rows.categories.take(14)) { term ->
                        SitaraChip(
                            text = term.name,
                            selected = false,
                            onClick = { onCategory(term.slug) },
                            iconRes = when {
                                term.name.contains("عربي") -> R.drawable.ic_tab_arabic
                                term.name.contains("هنتاي") -> R.drawable.ic_tab_hentai
                                else -> null
                            },
                        )
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.loading && items.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(color = colors.acc)
                    }
                    state.error && items.isEmpty() -> SitaraErrorState(
                        message = stringResource(R.string.error_catalogue),
                        onRetry = { viewModel.load() },
                    )
                    else -> {
                        LaunchedEffect(items) {
                            FeedQueue.set(
                                refs = items.map { FeedQueue.refForId(it.id) },
                                related = items.map {
                                    FeedQueue.video(
                                        ref = FeedQueue.refForId(it.id),
                                        title = it.title,
                                        thumbnail = it.thumbnail,
                                        durationSeconds = it.durationSeconds.toInt(),
                                        studio = it.studioName,
                                    )
                                },
                            )
                        }
                        val gridState = rememberLazyGridState()
                        LaunchedEffect(gridState, items.size, state.endReached) {
                            snapshotFlow {
                                gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            }.collect { last ->
                                if (items.isNotEmpty() && last >= items.size - 6) viewModel.loadMore()
                            }
                        }
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 24.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(items, key = { it.id }) { video ->
                                CompactVideoCard(
                                    video = video,
                                    onClick = { onOpen(video.id) },
                                )
                            }
                            if (!state.endReached && items.isNotEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        androidx.compose.material3.CircularProgressIndicator(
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

        if (confirmed) {
            Text(
                text = stringResource(R.string.refresh_done),
                color = colors.ink,
                fontSize = 12.sp,
                fontFamily = IosFonts,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .clip(CircleShape)
                    .background(colors.fill)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}
