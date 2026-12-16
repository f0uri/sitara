package com.youssef.sitara.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.youssef.sitara.data.store.SiteEntry
import com.youssef.sitara.data.store.SiteStore
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * His own list of sites: rename, reorder, remove, add by address. Nothing is invented: a new site
 * takes the host as its label until the page itself gives a title.
 */
@Composable
fun SiteManagerSheet(
    sites: List<SiteEntry>,
    desktop: Boolean,
    onDesktopChange: (Boolean) -> Unit,
    onSitesChange: (List<SiteEntry>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = sitaraColors()
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SiteEntry?>(null) }
    var draft by remember { mutableStateOf("") }

    Surface(
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        color = colors.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.sites_title),
                    color = colors.ink,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = IosFonts,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.sites_add),
                    tint = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .tapClickable { draft = ""; adding = true }
                        .padding(8.dp)
                        .size(20.dp),
                )
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.mini_close),
                    tint = colors.ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .tapClickable { onDismiss() }
                        .padding(8.dp)
                        .size(20.dp),
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sites_desktop),
                        color = colors.ink,
                        fontSize = 14.sp,
                        fontFamily = IosFonts,
                    )
                    Text(
                        text = stringResource(R.string.sites_desktop_note),
                        color = colors.mute,
                        fontSize = 11.sp,
                        fontFamily = IosFonts,
                    )
                }
                com.youssef.sitara.ui.theme.SitaraSwitch(
                    checked = desktop,
                    onCheckedChange = onDesktopChange,
                )
            }
            if (sites.isEmpty()) {
                Text(
                    text = stringResource(R.string.sites_empty),
                    color = colors.mute,
                    fontSize = 13.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            }
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(sites, key = { it.id }) { site ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = site.label,
                                color = colors.ink,
                                fontSize = 14.sp,
                                fontFamily = IosFonts,
                                maxLines = 1,
                            )
                            Text(
                                text = site.url,
                                color = colors.mute,
                                fontSize = 11.sp,
                                fontFamily = IosFonts,
                                maxLines = 1,
                            )
                        }
                        SmallButton(Icons.Filled.ArrowUpward) {
                            val index = sites.indexOf(site)
                            if (index > 0) {
                                val next = sites.toMutableList()
                                next.removeAt(index)
                                next.add(index - 1, site)
                                onSitesChange(next)
                            }
                        }
                        SmallButton(Icons.Filled.ArrowDownward) {
                            val index = sites.indexOf(site)
                            if (index in 0 until sites.size - 1) {
                                val next = sites.toMutableList()
                                next.removeAt(index)
                                next.add(index + 1, site)
                                onSitesChange(next)
                            }
                        }
                        SmallButton(Icons.Filled.Edit) {
                            renaming = site
                            draft = site.label
                        }
                        SmallButton(Icons.Filled.Close) {
                            onSitesChange(sites.filterNot { it.id == site.id })
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.sites_add), fontFamily = IosFonts) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.sites_address), fontFamily = IosFonts) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val url = SiteStore.normalise(draft)
                    if (url != null) {
                        onSitesChange(
                            sites + SiteEntry(
                                id = "site-" + System.currentTimeMillis(),
                                url = url,
                                label = SiteStore.hostOf(url),
                            )
                        )
                    }
                    adding = false
                }) { Text(stringResource(R.string.sites_save), fontFamily = IosFonts) }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }) {
                    Text(stringResource(R.string.sites_cancel), fontFamily = IosFonts)
                }
            },
        )
    }

    renaming?.let { site ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.sites_rename), fontFamily = IosFonts) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.sites_label), fontFamily = IosFonts) },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val label = draft.trim()
                    if (label.isNotEmpty()) {
                        onSitesChange(sites.map { if (it.id == site.id) it.copy(label = label) else it })
                    }
                    renaming = null
                }) { Text(stringResource(R.string.sites_save), fontFamily = IosFonts) }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) {
                    Text(stringResource(R.string.sites_cancel), fontFamily = IosFonts)
                }
            },
        )
    }
}

@Composable
private fun SmallButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val colors = sitaraColors()
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = colors.mute,
        modifier = Modifier
            .clip(CircleShape)
            .tapClickable { onClick() }
            .padding(6.dp)
            .size(16.dp),
    )
}
