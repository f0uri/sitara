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
        if (pageUrl != null) viewModel.loadUrl(pageUrl) else viewModel.load(videoId)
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

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = colors.ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .tapClickable { onBack() }
                    .padding(10.dp)
                    .size(24.dp)
            )
            Text(
                text = when (val current = state) {
                    is PlayerUiState.Native -> current.title.ifBlank { current.stream.site.displayName }
                    is PlayerUiState.Fallback -> current.title.ifBlank { stringResource(R.string.player_title) }
                    else -> stringResource(R.string.player_title)
                },
                color = colors.ink,
                fontSize = 15.sp,
                fontFamily = IosFonts,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            SourceChip(native = state is PlayerUiState.Native)
            Icon(
                imageVector = Icons.Filled.OpenInBrowser,
                contentDescription = stringResource(R.string.open_in_browser),
                tint = colors.ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .tapClickable {
                        when (val current = state) {
                            is PlayerUiState.Native -> Browser.open(context, current.stream.pageUrl)
                            is PlayerUiState.Fallback -> Browser.open(context, current.url)
                            else -> Unit
                        }
                    }
                    .padding(10.dp)
                    .size(24.dp)
            )
        }

        Box(modifier = Modifier.weight(1f)) {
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
                    onBack = onBack,
                    onFallback = { reason -> viewModel.useProviderPlayer(reason) },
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
        }

        Text(
            text = when (val current = state) {
                is PlayerUiState.Native -> stringResource(R.string.player_native_hint)
                is PlayerUiState.Fallback -> stringResource(R.string.player_fallback_hint)
                else -> stringResource(R.string.player_hint)
            },
            color = colors.mute,
            fontSize = 11.sp,
            fontFamily = IosFonts,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        )
    }
}

/** Which player is on screen, always visible: "native" or "via AdultEmbed". */
@Composable
private fun SourceChip(native: Boolean) {
    val colors = sitaraColors()
    Text(
        text = stringResource(if (native) R.string.player_native else R.string.player_via_provider),
        color = if (native) colors.on else colors.mute,
        fontSize = 10.sp,
        fontFamily = IosFonts,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.fill)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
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
