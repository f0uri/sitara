package com.youssef.sitara.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.youssef.sitara.R
import com.youssef.sitara.data.FeedQueue
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.ui.common.VideoCard
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraChip
import com.youssef.sitara.ui.theme.SitaraErrorState
import com.youssef.sitara.ui.theme.SitaraLoading
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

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
    LaunchedEffect(Unit) { viewModel.start() }

    val colors = sitaraColors()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = colors.ink,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = IosFonts,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.tab_browse),
                    tint = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .tapClickable { onSearch() }
                        .padding(10.dp)
                        .size(24.dp)
                )
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = stringResource(R.string.settings_title),
                    tint = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .tapClickable { onSettings() }
                        .padding(10.dp)
                        .size(24.dp)
                )
            }
        }

        val update = state.updateVersion
        if (update != null) {
            item {
                Text(
                    text = stringResource(R.string.update_available, update),
                    color = colors.acc,
                    fontSize = 13.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .clip(CircleShape)
                        .tapClickable { onSettings() }
                        .padding(vertical = 6.dp)
                )
            }
        }

        if (state.rows.categories.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.rows.categories.take(14)) { term ->
                        SitaraChip(
                            text = term.name,
                            selected = false,
                            onClick = { onCategory(term.slug) }
                        )
                    }
                }
            }
        }

        when {
            state.loading -> item {
                Column(modifier = Modifier.height(320.dp)) {
                    SitaraLoading(message = stringResource(R.string.loading_catalogue))
                }
            }
            state.error && state.rows.newest.isEmpty() -> item {
                Column(modifier = Modifier.height(320.dp)) {
                    SitaraErrorState(
                        message = stringResource(R.string.error_catalogue),
                        onRetry = { viewModel.load() }
                    )
                }
            }
            else -> {
                catalogueSection(R.string.section_newest, state.rows.newest, onOpen)
                catalogueSection(R.string.section_trending, state.rows.trending, onOpen)
                catalogueSection(R.string.section_popular, state.rows.popular, onOpen)
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.home_footer),
                color = colors.mute,
                fontSize = 11.sp,
                fontFamily = IosFonts,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

private fun LazyListScope.catalogueSection(
    titleRes: Int,
    videos: List<Video>,
    onOpen: (Long) -> Unit,
) {
    if (videos.isEmpty()) return
    item {
        Text(
            text = stringResource(titleRes),
            color = sitaraColors().ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = IosFonts,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp)
        )
    }
    item {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(videos) { video ->
                VideoCard(
                    video = video,
                    onClick = {
                        // The row he tapped is the list the player will autoplay through.
                        FeedQueue.set(videos.map { FeedQueue.refForId(it.id) })
                        onOpen(video.id)
                    },
                    width = 220.dp
                )
            }
        }
    }
}
