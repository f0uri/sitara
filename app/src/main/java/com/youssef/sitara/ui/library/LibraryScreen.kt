package com.youssef.sitara.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.ui.common.VideoCard
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraEmptyState
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * Favourites and history, both of them lists of ids and titles kept in this app's own storage.
 * Erasing the history is one tap and it is gone from the device.
 */
@Composable
fun LibraryScreen(
    container: AppContainer,
    onOpen: (Long) -> Unit,
    onSettings: () -> Unit,
) {
    val colors = sitaraColors()
    var favourites by remember { mutableStateOf(container.library.favourites()) }
    var history by remember { mutableStateOf(container.library.history()) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.tab_library),
                    color = colors.ink,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = IosFonts,
                    modifier = Modifier.weight(1f)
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

        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.favourites),
                    color = colors.ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = IosFonts,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (favourites.isEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Text(
                    text = stringResource(R.string.favourites_empty),
                    color = colors.mute,
                    fontSize = 13.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(favourites, key = { "fav-${it.id}" }) { entry ->
                VideoCard(
                    video = Video(id = entry.id, title = entry.title, thumbnail = entry.thumbnail),
                    onClick = { onOpen(entry.id) }
                )
            }
        }

        item(span = { GridItemSpan(2) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history),
                    color = colors.ink,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = IosFonts,
                    modifier = Modifier.weight(1f)
                )
                if (history.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.history_clear),
                        tint = colors.mute,
                        modifier = Modifier
                            .clip(CircleShape)
                            .tapClickable {
                                container.library.clearHistory()
                                history = emptyList()
                            }
                            .padding(8.dp)
                            .size(20.dp)
                    )
                }
            }
        }

        if (history.isEmpty()) {
            item(span = { GridItemSpan(2) }) {
                SitaraEmptyState(
                    message = stringResource(R.string.history_empty),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            items(history, key = { "hist-${it.id}" }) { entry ->
                VideoCard(
                    video = Video(id = entry.id, title = entry.title, thumbnail = entry.thumbnail),
                    onClick = { onOpen(entry.id) }
                )
            }
        }
    }
}
