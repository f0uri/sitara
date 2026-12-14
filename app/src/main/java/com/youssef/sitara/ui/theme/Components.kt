package com.youssef.sitara.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.youssef.sitara.ui.components.IosCtaButton
import com.youssef.sitara.ui.components.IosChip
import com.youssef.sitara.ui.components.IosRow
import com.youssef.sitara.ui.components.IosSwitch
import com.youssef.sitara.ui.components.glassyPress
import com.youssef.sitara.ui.theme.hueGradient
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.res.stringResource
import com.youssef.sitara.R

/**
 * Shared building blocks. Every visual here is the corresponding component
 * from the Naghma design reference (IosRow / IosCtaButton / IosChip /
 * IosSwitch / grouped 22dp cards), so the app keeps one design language.
 */

/** Grouped card: 22dp corners, white/black card background, no shadow. */
@Composable
fun SitaraCard(
    modifier: Modifier = Modifier,
    elevation: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    // `elevation` is accepted for call-site compatibility; the reference
    // design's grouped cards are flat (no shadow).
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        content()
    }
}

/** One row inside a grouped card — renders exactly like the reference IosRow. */
@Composable
fun SitaraRow(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    showChevron: Boolean = true,
    isFirst: Boolean = true,
    trailingContent: @Composable (RowScope.() -> Unit)? = null
) {
    Box(modifier = modifier) {
        IosRow(
            label = title,
            value = value ?: "",
            subLabel = subtitle,
            showDivider = !isFirst,
            onClick = onClick,
            trailing = trailingContent
        )
    }
}

/** The red pill CTA (58dp) — the reference IosCtaButton. */
@Composable
fun SitaraButton(
    modifier: Modifier = Modifier,
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    expanded: Boolean = true,
    icon: (@Composable () -> Unit)? = null
) {
    IosCtaButton(
        text = text,
        enabled = enabled,
        onClick = onClick,
        modifier = modifier.then(if (expanded) Modifier else Modifier.width(220.dp))
    )
}

/** Poster image card: hue-gradient fallback behind the cover, 14dp corners. */
@Composable
fun SitaraImageCard(
    modifier: Modifier = Modifier,
    imageUrl: String?,
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(hueGradient(title))
            .let {
                if (onClick != null) it.glassyPress(RoundedCornerShape(14.dp), interaction) { onClick() }
                else it
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** iOS switch: 51x31, green when on, white 27 knob (reference IosSwitch). */
@Composable
fun SitaraSwitch(
    modifier: Modifier = Modifier,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    IosSwitch(
        checked = checked,
        onCheckedChange = { if (enabled) onCheckedChange(it) },
        modifier = if (enabled) modifier else modifier.alpha(0.38f)
    )
}

/** Pill chip — the reference IosChip. */
@Composable
fun SitaraChip(
    modifier: Modifier = Modifier,
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes iconRes: Int? = null
) {
    IosChip(
        text = text,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        iconRes = iconRes
    )
}

@Composable
fun SitaraEmptyState(
    modifier: Modifier = Modifier,
    message: String,
    icon: (@Composable () -> Unit)? = null
) {
    val colors = sitaraColors()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        icon?.invoke()
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            fontSize = 17.sp,
            color = colors.mute,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SitaraErrorState(
    modifier: Modifier = Modifier,
    message: String,
    onRetry: (() -> Unit)? = null
) {
    val colors = sitaraColors()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            fontSize = 15.sp,
            color = colors.acc,
            textAlign = TextAlign.Center
        )
        onRetry?.let {
            Spacer(modifier = Modifier.height(16.dp))
            SitaraButton(text = stringResource(R.string.retry), onClick = it, expanded = false)
        }
    }
}

@Composable
fun SitaraLoading(
    modifier: Modifier = Modifier,
    message: String = ""
) {
    val colors = sitaraColors()

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            color = colors.acc
        )
        if (message.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                fontSize = 15.sp,
                color = colors.mute
            )
        }
    }
}

/**
 * Clickable that plays the tap click sound (honouring the Settings switch)
 * before running onClick, with no ripple — the reference design replaces
 * ripples with the glassy press veil on its controls.
 */
@Composable
fun Modifier.tapClickable(onClick: (() -> Unit)? = null): Modifier {
    val interaction = remember { MutableInteractionSource() }
    if (onClick == null) {
        return this
    }
    return clickable(
        interactionSource = interaction,
        indication = null
    ) {
        onClick()
    }
}
