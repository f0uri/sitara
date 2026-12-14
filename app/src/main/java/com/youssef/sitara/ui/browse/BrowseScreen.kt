package com.youssef.sitara.ui.browse

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.youssef.sitara.R
import com.youssef.sitara.data.FeedQueue
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.data.repository.BrowseQuery
import com.youssef.sitara.ui.common.VideoCard
import com.youssef.sitara.ui.details.DetailsSheet
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraChip
import com.youssef.sitara.ui.theme.SitaraEmptyState
import com.youssef.sitara.ui.theme.SitaraErrorState
import com.youssef.sitara.ui.theme.SitaraLoading
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    container: AppContainer,
    initialCategory: String?,
    onOpen: (Long) -> Unit,
) {
    val viewModel: BrowseViewModel = viewModel(
        factory = viewModelFactory { initializer { BrowseViewModel(container) } }
    )
    val state by viewModel.state.collectAsState()
    LaunchedEffect(initialCategory) {
        viewModel.start(initialCategory)
        viewModel.applyCategory(initialCategory)
    }

    val colors = sitaraColors()
    var searchText by remember { mutableStateOf("") }
    var filtersOpen by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Video?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.fill)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = searchText,
                    onValueChange = {
                        searchText = it
                        viewModel.setSearch(it)
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = colors.ink,
                        fontSize = 15.sp,
                        fontFamily = IosFonts
                    ),
                    cursorBrush = SolidColor(colors.acc),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (searchText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_hint),
                                color = colors.mute,
                                fontSize = 15.sp,
                                fontFamily = IosFonts
                            )
                        }
                        inner()
                    }
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.fill)
                    .tapClickable { filtersOpen = true }
                    .padding(11.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = stringResource(R.string.filters_title),
                    tint = colors.ink,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val orientations = listOf(
                BrowseQuery.ORIENTATION_ALL to R.string.orientation_all,
                BrowseQuery.ORIENTATION_STRAIGHT to R.string.orientation_straight,
                BrowseQuery.ORIENTATION_GAY to R.string.orientation_gay,
                BrowseQuery.ORIENTATION_TRANS to R.string.orientation_trans,
                BrowseQuery.ORIENTATION_BI to R.string.orientation_bi,
            )
            items(orientations) { pair ->
                SitaraChip(
                    text = stringResource(pair.second),
                    selected = state.query.orientation == pair.first,
                    onClick = { viewModel.setOrientation(pair.first) }
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.loading && state.videos.isNotEmpty(),
            onRefresh = { viewModel.retry() },
            modifier = Modifier.weight(1f),
        ) {
        when {
            state.loading -> SitaraLoading(message = stringResource(R.string.loading_catalogue))
            state.error && state.videos.isEmpty() -> SitaraErrorState(
                message = stringResource(R.string.error_catalogue),
                onRetry = { viewModel.retry() }
            )
            state.videos.isEmpty() -> SitaraEmptyState(message = stringResource(R.string.browse_empty))
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.videos, key = { it.id }) { video ->
                    VideoCard(video = video, onClick = { selected = video })
                }
                if (!state.endReached) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = colors.acc,
                                modifier = Modifier.size(24.dp)
                            )
                            LaunchedEffect(state.videos.size) { viewModel.loadMore() }
                        }
                    }
                }
            }
        }
        }
    }

    if (filtersOpen) {
        FilterSheet(
            categories = state.categories,
            selected = state.query.categories,
            sort = state.query.sort,
            onApply = { slugs, sort ->
                viewModel.setCategories(slugs)
                viewModel.setSort(sort)
                filtersOpen = false
            },
            onClear = {
                viewModel.clearFilters()
                filtersOpen = false
            },
            onDismiss = { filtersOpen = false }
        )
    }

    selected?.let { video ->
        DetailsSheet(
            video = video,
            container = container,
            onPlay = {
                selected = null
                // The grid on screen is the list the player will autoplay through.
                FeedQueue.set(state.videos.map { FeedQueue.refForId(it.id) })
                onOpen(video.id)
            },
            onDismiss = { selected = null }
        )
    }
}
