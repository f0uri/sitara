package com.youssef.sitara.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.vectorResource
import androidx.compose.material.icons.filled.Language
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import com.youssef.sitara.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.sitara.ui.theme.IosColors
import com.youssef.sitara.ui.theme.IosFonts

/** The tabs of the app: الرئيسية / بحث / هنتاي / مكتبتي. */
enum class SitaraTab { HOME, BROWSER, FEED, BROWSE, LIBRARY }

/**
 * Floating glass pill tab bar (HTML .bar): translucent material, 3 tabs,
 * sliding fill thumb, active tab in red. Soft haptic on every tap.
 */
@Composable
fun BottomTabBar(
    current: SitaraTab,
    onTabSelected: (SitaraTab) -> Unit,
    modifier: Modifier = Modifier,
    retapTick: Int = 0
) {
    val haptic = LocalHapticFeedback.current
    val tabs = listOf(
        Triple(SitaraTab.HOME, Icons.Filled.Home, R.string.tab_home),
        Triple(SitaraTab.BROWSE, Icons.Filled.Search, R.string.tab_browse),
        Triple(SitaraTab.FEED, ImageVector.vectorResource(R.drawable.ic_tab_feed), R.string.tab_feed),
        Triple(SitaraTab.BROWSER, Icons.Filled.Language, R.string.tab_browser),
        Triple(SitaraTab.LIBRARY, Icons.Filled.Bookmark, R.string.tab_library)
    )
    val selectedIndex = tabs.indexOfFirst { it.first == current }.coerceAtLeast(0)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            // Transparent glass: the content behind the bar shows through.
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.45f))
            .padding(5.dp)
    ) {
        // Thumb: one third of the inner width. In RTL (Arabic) it slides
        // left from the right edge; in LTR (English) it slides right.
        val thumbWidth = (maxWidth - 10.dp) / 3
        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val thumbX by animateDpAsState(
            targetValue = if (isRtl) thumbWidth * -selectedIndex.toFloat() else thumbWidth * selectedIndex.toFloat(),
            animationSpec = spring(stiffness = 300f, dampingRatio = 0.8f),
            label = "tabThumb"
        )
        // absoluteOffset, NOT offset: offset is RTL-mirrored, so with the
        // direction-dependent sign above the thumb lands on the selected
        // tab in both RTL (Arabic) and LTR (English).
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .absoluteOffset(x = thumbX)
                .size(width = thumbWidth, height = 52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            tabs.forEach { (tab, icon, labelRes) ->
                TabItem(
                    selected = tab == current,
                    icon = icon,
                    label = stringResource(labelRes),
                    retapTick = retapTick,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onTabSelected(tab)
                    }
                )
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    retapTick: Int = 0
) {
    val tabInteraction = remember { MutableInteractionSource() }
    // Re-tap pulse: tapping the tab you are already on changes no screen,
    // so the selected tab briefly shrinks and springs back instead.
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(retapTick) {
        if (selected && retapTick > 0) {
            pulse.animateTo(0.93f, tween(90))
            pulse.animateTo(1f, spring(stiffness = 500f, dampingRatio = 0.7f))
        }
    }
    Box(
        modifier = Modifier
            .weight(1f)
            // The selected tab sits on the grey thumb pill, so its press
            // needs a stronger veil and shrink to read clearly against it.
            .glassyPress(
                RoundedCornerShape(16.dp),
                tabInteraction,
                pressedVeil = if (selected) 0.22f else 0.12f,
                pressedScale = if (selected) 0.93f else 0.95f
            ) {
                onClick()
            }
            .graphicsLayer(scaleX = pulse.value, scaleY = pulse.value)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) IosColors.Accent
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = label,
                color = if (selected) IosColors.Accent
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = IosFonts
            )
        }
    }
}
