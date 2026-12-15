package com.youssef.sitara.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import android.content.Intent
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import com.youssef.sitara.data.MiniPlayer
import com.youssef.sitara.data.MiniSession
import com.youssef.sitara.ui.common.CompactVideoCard
import com.youssef.sitara.data.FeedQueue
import com.youssef.sitara.data.RelatedVideo
import com.youssef.sitara.data.api.Video
import com.youssef.sitara.ui.theme.SitaraChip
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.SitaraButton
import com.youssef.sitara.ui.theme.SitaraLoading
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable
import com.youssef.sitara.util.Browser
import com.youssef.sitara.util.PlayerUrls

/**
 * The player screen.
 *
 * The app's own player comes first: a catalogue row or a tube page is resolved on device and
 * played by ExoPlayer, with no page script and no ads anywhere near it. The provider's WebView
 * player is kept as a labelled fallback for anything the resolver cannot match with confidence
 * or the decoder cannot play, and the phone's browser is always one tap away.
 */
@Composable
fun PlayerScreen(
    container: AppContainer,
    videoId: Long,
    pageUrl: String?,
    onBack: () -> Unit,
    onNext: (Long) -> Unit,
    onNextUrl: (String) -> Unit,
) {
    val viewModel: PlayerViewModel = viewModel(
        factory = viewModelFactory { initializer { PlayerViewModel(container) } }
    )
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val colors = sitaraColors()

    var browserMode by remember { mutableStateOf(container.settings.openInBrowser) }
    var openedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(videoId, pageUrl) {
        MiniPlayer.stop()
        if (pageUrl != null) viewModel.loadUrl(pageUrl) else viewModel.load(videoId)
    }

    /** Back hands the video to the small window, then leaves the screen. */
    fun leavePlayer() {
        (viewModel.state.value as? PlayerUiState.Native)?.let { current ->
            MiniPlayer.start(
                MiniSession(
                    stream = current.stream,
                    title = current.title,
                    videoId = viewModel.currentVideoId(),
                    pageUrl = viewModel.currentPageUrl(),
                )
            )
        }
        onBack()
    }

    val fallback = state as? PlayerUiState.Fallback
    LaunchedEffect(fallback?.url, browserMode) {
        if (browserMode && !openedOnce && fallback != null) {
            openedOnce = true
            Browser.open(context, fallback.url)
        }
    }

    /** What comes after this in the list he opened it from, if anything. */
    fun playNext() {
        when (val next = viewModel.nextRef()) {
            null -> onBack()
            else -> when {
                next.startsWith("id:") -> onNext(next.removePrefix("id:").toLongOrNull() ?: return onBack())
                next.startsWith("tube:") -> onNextUrl(next.removePrefix("tube:"))
                else -> onBack()
            }
        }
    }

    val video by viewModel.watch.collectAsState()
    val queueRelated = FeedQueue.relatedExcept(viewModel.ref)
    val catalogueRelated by viewModel.related.collectAsState()
    val shareUrl = when (val current = state) {
        is PlayerUiState.Native -> current.stream.pageUrl
        is PlayerUiState.Fallback -> current.url
        else -> ""
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ---- the player, pinned at the top --------------------------------------------
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
        ) {
            when (val current = state) {
                is PlayerUiState.Loading -> SitaraLoading(message = stringResource(R.string.player_preparing))
                is PlayerUiState.Failed -> FailureCard(
                    step = current.step,
                    detail = current.detail,
                    onRetry = { viewModel.retry() },
                    onBrowser = {
                        viewModel.preferBrowser()
                        browserMode = true
                        openedOnce = false
                    }
                )
                is PlayerUiState.Native -> NativePlayer(
                    stream = current.stream,
                    title = current.title,
                    startPositionMs = viewModel.resumePosition(),
                    initialSpeed = viewModel.speed,
                    onSavePosition = { position, duration -> viewModel.savePosition(position, duration) },
                    onSpeedChange = { viewModel.speed = it },
                    onEnded = { playNext() },
                    onBack = { leavePlayer() },
                    onFallback = { reason -> viewModel.useProviderPlayer(reason) },
                    hasNext = viewModel.nextRef() != null,
                    onNext = { playNext() },
                )
                is PlayerUiState.Fallback -> {
                    if (browserMode) {
                        BrowserCard(
                            onReopen = { Browser.open(context, current.url) },
                            onInApp = {
                                viewModel.preferInApp()
                                browserMode = false
                            }
                        )
                    } else {
                        PlayerWebView(
                            url = current.url,
                            onShellError = { detail ->
                                viewModel.reportFailure(PlayStep.SHELL, detail)
                            }
                        )
                    }
                }
            }

            // The player draws its own bar; everything else needs a way back.
            if (state !is PlayerUiState.Native) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .tapClickable { leavePlayer() }
                        .padding(8.dp)
                        .size(20.dp),
                )
            }
        }

        // ---- the page under it: title, line, actions, then the rest as a grid ----------
        val watchGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        LaunchedEffect(watchGridState, catalogueRelated.size) {
            androidx.compose.runtime.snapshotFlow {
                watchGridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            }.collect { last ->
                if (catalogueRelated.isNotEmpty() && last >= catalogueRelated.size - 4) {
                    viewModel.loadMoreRelated()
                }
            }
        }
        LazyVerticalGrid(
            state = watchGridState,
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                WatchHeader(
                    title = when (val current = state) {
                        is PlayerUiState.Native -> current.title.ifBlank { stringResource(R.string.app_name) }
                        is PlayerUiState.Fallback -> current.title.ifBlank { stringResource(R.string.player_title) }
                        else -> video?.title ?: stringResource(R.string.player_title)
                    },
                    video = video,
                    canShare = shareUrl.isNotBlank(),
                    onShare = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareUrl)
                        }
                        context.startActivity(Intent.createChooser(intent, null))
                    },
                    onBrowser = {
                        if (shareUrl.isNotBlank()) Browser.open(context, shareUrl)
                    },
                )
            }
            // What comes next in the list he opened, then the fresh query for this video.
            if (queueRelated.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle(stringResource(R.string.watch_related))
                }
                items(queueRelated, key = { it.ref }) { item ->
                    RelatedCard(
                        item = item,
                        onClick = {
                            when {
                                item.ref.startsWith("id:") ->
                                    item.ref.removePrefix("id:").toLongOrNull()?.let(onNext)
                                item.ref.startsWith("tube:") ->
                                    onNextUrl(item.ref.removePrefix("tube:"))
                            }
                        },
                    )
                }
            }
            if (catalogueRelated.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle(stringResource(R.string.watch_more))
                }
                items(catalogueRelated, key = { "v" + it.id }) { video ->
                    CompactVideoCard(video = video, onClick = { onNext(video.id) })
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    val colors = sitaraColors()
    Text(
        text = text,
        color = colors.ink,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        fontFamily = IosFonts,
    )
}

/** Title, the channel line, the actions and the tags: the YouTube order, adapted. */
@Composable
private fun WatchHeader(
    title: String,
    video: Video?,
    canShare: Boolean,
    onShare: () -> Unit,
    onBrowser: () -> Unit,
) {
    val colors = sitaraColors()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            color = colors.ink,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = IosFonts,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        val line = video?.viewCount?.takeIf { it > 0 }?.let {
            java.text.NumberFormat.getIntegerInstance().format(it) + " " +
                stringResource(R.string.watch_views)
        }.orEmpty()
        if (line.isNotBlank()) {
            Text(
                text = line,
                color = colors.mute,
                fontSize = 12.sp,
                fontFamily = IosFonts,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canShare) {
                ActionPill(
                    icon = Icons.Filled.Share,
                    label = stringResource(R.string.watch_share),
                    onClick = onShare,
                )
                ActionPill(
                    icon = Icons.Filled.OpenInBrowser,
                    label = stringResource(R.string.open_in_browser),
                    onClick = onBrowser,
                )
            }
        }
        val tags = (video?.tags ?: emptyList()).take(6)
        if (tags.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { tag ->
                    SitaraChip(text = tag.name, selected = false, onClick = { })
                }
            }
        }
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = sitaraColors()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.fill)
            .tapClickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(16.dp))
        Text(text = label, color = colors.ink, fontSize = 12.sp, fontFamily = IosFonts)
    }
}

/** One card of the watch page grid: frame, runtime, two lines of title, one line of meta. */
@Composable
private fun RelatedCard(item: RelatedVideo, onClick: () -> Unit) {
    val colors = sitaraColors()
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.tapClickable { onClick() },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.fill),
        ) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (item.durationSeconds > 0) {
                Text(
                    text = com.youssef.sitara.ui.common.clockOf(item.durationSeconds),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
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
        item.studio?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                color = colors.mute,
                fontSize = 10.sp,
                fontFamily = IosFonts,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FailureCard(
    step: PlayStep,
    detail: String,
    onRetry: () -> Unit,
    onBrowser: () -> Unit,
) {
    val colors = sitaraColors()
    val title = when (step) {
        PlayStep.RESOLVE -> R.string.player_error_resolve
        PlayStep.EMBED -> R.string.player_error_embed
        PlayStep.SHELL -> R.string.player_error_shell
        PlayStep.PLAYER -> R.string.player_error_player
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(title),
            color = colors.acc,
            fontSize = 16.sp,
            fontFamily = IosFonts,
            textAlign = TextAlign.Center
        )
        if (detail.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = detail,
                color = colors.mute,
                fontSize = 12.sp,
                fontFamily = IosFonts,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(20.dp))
        SitaraButton(text = stringResource(R.string.retry), onClick = onRetry)
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.open_in_browser),
            color = colors.ink,
            fontSize = 15.sp,
            fontFamily = IosFonts,
            modifier = Modifier
                .clip(CircleShape)
                .background(colors.fill)
                .tapClickable { onBrowser() }
                .padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun BrowserCard(onReopen: () -> Unit, onInApp: () -> Unit) {
    val colors = sitaraColors()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.player_in_browser),
            color = colors.ink,
            fontSize = 16.sp,
            fontFamily = IosFonts,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        SitaraButton(text = stringResource(R.string.player_reopen), onClick = onReopen)
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.player_back_in_app),
            color = colors.mute,
            fontSize = 14.sp,
            fontFamily = IosFonts,
            modifier = Modifier
                .clip(CircleShape)
                .tapClickable { onInApp() }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

/**
 * The provider's player page, kept for the fallback. JavaScript, DOM storage and third-party
 * cookies are all required by its iframe chain; everything else is closed, and a top-level
 * navigation away from the provider is cancelled so an ad cannot walk the app off the player.
 */
@Composable
private fun PlayerWebView(url: String, onShellError: (String) -> Unit) {
    val context = LocalContext.current
    val activity = context.findActivity()
    var customView by remember { mutableStateOf<View?>(null) }

    BackHandler(enabled = customView != null) {
        customView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            customView = null
        }
    }

    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black),
        factory = { ctx ->
            WebView(ctx).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.databaseEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.loadsImagesAutomatically = true
                settings.setSupportMultipleWindows(false)
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                webChromeClient = object : WebChromeClient() {
                    override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                        val decor = activity?.window?.decorView as? FrameLayout
                        if (decor == null) {
                            callback.onCustomViewHidden()
                            return
                        }
                        customView = view
                        decor.addView(
                            view,
                            FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                        )
                    }

                    override fun onHideCustomView() {
                        customView?.let { view -> (view.parent as? ViewGroup)?.removeView(view) }
                        customView = null
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        // Only the provider's own pages may replace the player; the player's
                        // inner frames are not top-level navigations and are untouched.
                        return !PlayerUrls.isProviderHost(request.url.host)
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError,
                    ) {
                        if (request.isForMainFrame) {
                            onShellError("${error.errorCode}: ${error.description}")
                        }
                    }
                }
                loadUrl(url)
            }
        },
        onRelease = { webView ->
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.destroy()
        }
    )

    DisposableEffect(Unit) {
        onDispose {
            customView?.let { view -> (view.parent as? ViewGroup)?.removeView(view) }
            customView = null
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
