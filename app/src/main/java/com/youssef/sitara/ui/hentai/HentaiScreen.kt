package com.youssef.sitara.ui.hentai

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.FeedQueue
import com.youssef.sitara.data.tube.TubeItem
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraLoading
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The hentai tab: three rows, one per site, straight from that site's own hentai listing.
 * Tapping a card opens the app's own player on that page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HentaiScreen(
    container: AppContainer,
    onOpen: (String) -> Unit,
) {
    val viewModel: HentaiViewModel = viewModel(
        factory = viewModelFactory { initializer { HentaiViewModel(container) } }
    )
    val state by viewModel.state.collectAsState()
    val colors = sitaraColors()

    // Every entry reads the listings again: opening the tab, coming back from the player, and
    // coming back from the background.
    LaunchedEffect(Unit) { viewModel.load(refresh = true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.load(refresh = true)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.load(refresh = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
    when {
        state.loading && state.sections.isEmpty() -> SitaraLoading(message = stringResource(R.string.hentai_loading))
        state.failed -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.hentai_error),
                color = colors.mute,
                fontSize = 14.sp,
                fontFamily = IosFonts,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.retry),
                color = colors.ink,
                fontSize = 15.sp,
                fontFamily = IosFonts,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.fill)
                    .tapClickable { viewModel.load(refresh = true) }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
        else -> {
            val rows = state.sections
            LaunchedEffect(rows) {
                FeedQueue.set(rows.flatMap { section -> section.items.map { FeedQueue.refForTube(it.pageUrl) } })
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(rows) { section ->
                    // No site name on screen: the rows are simply more of the same list.
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
                        items(section.items) { item ->
                            TubeCard(item) { onOpen(item.pageUrl) }
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun TubeCard(item: TubeItem, onClick: () -> Unit) {
    val colors = sitaraColors()
    Column(
        modifier = Modifier
            .width(160.dp)
            .padding(end = 12.dp)
            .tapClickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(90.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.fill)
        ) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.durationSeconds > 0) {
                Text(
                    text = "${item.durationSeconds / 60}:${(item.durationSeconds % 60).toString().padStart(2, '0')}",
                    color = androidx.compose.ui.graphics.Color.White,
                    fontSize = 10.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = colors.ink,
            fontSize = 12.sp,
            fontFamily = IosFonts,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
