package com.youssef.sitara.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.sitara.R
import com.youssef.sitara.data.api.Term
import com.youssef.sitara.data.repository.BrowseQuery
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraButton
import com.youssef.sitara.ui.theme.SitaraChip
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The filter sheet: order and categories, nothing else. Every filter here maps to a parameter
 * AdultEmbed documents, so nothing on this sheet can silently do nothing.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    categories: List<Term>,
    selected: List<String>,
    sort: String,
    onApply: (List<String>, String) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = sitaraColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var chosen by remember { mutableStateOf(selected) }
    var order by remember { mutableStateOf(sort) }

    val sorts = listOf(
        BrowseQuery.SORT_NEWEST to R.string.sort_newest,
        BrowseQuery.SORT_TRENDING to R.string.sort_trending,
        BrowseQuery.SORT_POPULAR to R.string.sort_popular,
        BrowseQuery.SORT_LONGEST to R.string.sort_longest,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = stringResource(R.string.filters_title),
                color = colors.ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = IosFonts
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.sort_title),
                color = colors.mute,
                fontSize = 13.sp,
                fontFamily = IosFonts
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sorts.forEach { pair ->
                    SitaraChip(
                        text = stringResource(pair.second),
                        selected = order == pair.first,
                        onClick = { order = pair.first }
                    )
                }
            }
            if (categories.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = stringResource(R.string.categories_title),
                    color = colors.mute,
                    fontSize = 13.sp,
                    fontFamily = IosFonts
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.take(40).forEach { term ->
                        SitaraChip(
                            text = term.name,
                            selected = chosen.contains(term.slug),
                            onClick = {
                                chosen = if (chosen.contains(term.slug)) {
                                    chosen - term.slug
                                } else {
                                    chosen + term.slug
                                }
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.filters_clear),
                    color = colors.mute,
                    fontSize = 15.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .tapClickable { onClear() }
                        .padding(vertical = 12.dp, horizontal = 8.dp)
                )
                Spacer(Modifier.width(12.dp))
                SitaraButton(
                    text = stringResource(R.string.filters_apply),
                    onClick = { onApply(chosen, order) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
