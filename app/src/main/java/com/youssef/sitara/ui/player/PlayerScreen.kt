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
 * The provider's player is a web page, so this is a WebView and there is no stream to hand to a
 * native player — its terms also forbid covering or replacing the player and its ads. The
 * address is asked for on every visit and never stored: the signed URL lives two hours and the
 * token inside it ninety seconds.
 *
 * Because a WebView cannot be trusted to draw video on every device, the phone's own browser is
 * one tap away, and the choice is remembered.
 */
@Composable
fun PlayerScreen(
    container: AppContainer,
    videoId: Long,
    onBack: () -> Unit,
) {
    val viewModel: PlayerViewModel = viewModel(
        factory = viewModelFactory { initializer { PlayerViewModel(container) } }
    )
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val colors = sitaraColors()

    var browserMode by remember { mutableStateOf(container.settings.openInBrowser) }
    var openedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(videoId) { viewModel.load(videoId) }

    val ready = state as? PlayerUiState.Ready
    LaunchedEffect(ready?.url, browserMode) {
        if (browserMode && !openedOnce && ready != null) {
            openedOnce = true
            Browser.open(context, ready.url)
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
                text = stringResource(R.string.player_title),
                color = colors.ink,
                fontSize = 17.sp,
                fontFamily = IosFonts,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.OpenInBrowser,
                contentDescription = stringResource(R.string.open_in_browser),
                tint = colors.ink,
                modifier = Modifier
                    .clip(CircleShape)
                    .tapClickable {
                        ready?.let { Browser.open(context, it.url) }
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
                is PlayerUiState.Ready -> {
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
            text = stringResource(R.string.player_hint),
            color = colors.mute,
            fontSize = 11.sp,
            fontFamily = IosFonts,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )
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
 * The player page itself. JavaScript, DOM storage and third-party cookies are all required by
 * the provider's iframe chain; everything else is closed. There is no JavaScript bridge into
 * this app, file access is off, mixed content is refused, a new window is refused, and a
 * top-level navigation away from the provider is cancelled so an ad cannot walk the app off
 * the player.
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
