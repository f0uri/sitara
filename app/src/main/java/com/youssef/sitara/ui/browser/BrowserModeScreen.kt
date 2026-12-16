package com.youssef.sitara.ui.browser

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import com.youssef.sitara.data.store.SiteStore
import androidx.compose.material.icons.filled.Settings
import com.youssef.sitara.R
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.tube.TubeSite
import com.youssef.sitara.ui.theme.IosFonts
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.ui.theme.tapClickable

/**
 * The browsing mode: the site's own pages inside the app, with our player on top. A tap on a video
 * hands the page address to the resolver and plays here; the page itself never navigates away.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserModeScreen(
    container: AppContainer,
    onOpenVideo: (String) -> Unit,
    onLeave: () -> Unit,
) {
    val context = LocalContext.current
    val colors = sitaraColors()
    val store = remember { SiteStore(context) }
    var sites by remember { mutableStateOf(store.load()) }
    var currentId by remember { mutableStateOf(sites.firstOrNull()?.id) }
    var managing by remember { mutableStateOf(false) }
    var desktop by remember { mutableStateOf(container.settings.desktopSites) }
    var challengedHost by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(0f) }
    var loading by remember { mutableStateOf(true) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                // Pinch to zoom: the desktop layout is small on a phone screen.
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                val profile = BrowserProfile.viewport(desktop)
                useWideViewPort = profile.wideViewport
                loadWithOverviewMode = profile.overviewMode
                userAgentString = BrowserProfile.userAgent(
                    desktop,
                    WebSettings.getDefaultUserAgent(context),
                )
            }
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progress = newProgress / 100f
                    loading = newProgress < 100
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    val id = currentId ?: return
                    val site = sites.firstOrNull { it.id == id } ?: return
                    val clean = title?.trim()?.take(28).orEmpty()
                    if (clean.isEmpty()) return
                    if (site.label == SiteStore.hostOf(site.url)) {
                        val next = sites.map { if (it.id == id) it.copy(label = clean) else it }
                        sites = next
                        store.save(next)
                    }
                }

                override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: android.os.Message?,
                ): Boolean = false
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): Boolean {
                    val url = request?.url?.toString() ?: return false
                    if (TubeSite.isVideoPage(url)) {
                        onOpenVideo(url)
                        return true
                    }
                    return false
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                ): WebResourceResponse? {
                    val url = request?.url?.toString() ?: return null
                    return if (AdBlock.shouldBlock(url)) AdBlock.empty() else null
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    loading = true
                    canBack = view?.canGoBack() == true
                    canForward = view?.canGoForward() == true
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    val code = errorResponse?.statusCode ?: return
                    if (request?.isForMainFrame != true) return
                    if (code == 403 || code == 429 || code == 503) {
                        challengedHost = runCatching {
                            java.net.URI(view?.url ?: "").host
                        }.getOrNull()
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    loading = false
                    canBack = view?.canGoBack() == true
                    canForward = view?.canGoForward() == true
                }
            }
            sites.firstOrNull()?.let { loadUrl(it.url) }
        }
    }

    LaunchedEffect(desktop) {
        val profile = BrowserProfile.viewport(desktop)
        webView.settings.apply {
            useWideViewPort = profile.wideViewport
            loadWithOverviewMode = profile.overviewMode
            userAgentString = BrowserProfile.userAgent(
                desktop,
                WebSettings.getDefaultUserAgent(context),
            )
            setSupportZoom(profile.supportZoom)
            builtInZoomControls = profile.builtInZoom
            displayZoomControls = false
        }
        webView.reload()
    }

    DisposableEffect(webView) {
        onDispose {
            // Private by default: nothing from this tab survives it, unless he asked for one site.
            val host = runCatching { java.net.URI(webView.url ?: "").host }.getOrNull()
            val keep = host != null && container.settings.siteCookiesAllowed(host)
            if (!keep) {
                runCatching { android.webkit.CookieManager.getInstance().removeAllCookies(null) }
                runCatching { android.webkit.WebStorage.getInstance().deleteAllData() }
                webView.clearCache(true)
                webView.clearHistory()
                webView.clearFormData()
                runCatching { android.webkit.CookieManager.getInstance().flush() }
            }
            webView.stopLoading()
            webView.destroy()
        }
    }

    BackHandler {
        if (webView.canGoBack()) webView.goBack() else onLeave()
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ChromeButton(Icons.AutoMirrored.Filled.ArrowBack, R.string.back, canBack) {
                if (webView.canGoBack()) webView.goBack()
            }
            ChromeButton(Icons.AutoMirrored.Filled.ArrowForward, R.string.browser_forward, canForward) {
                if (webView.canGoForward()) webView.goForward()
            }
            ChromeButton(Icons.Filled.Refresh, R.string.browser_reload, sites.isNotEmpty()) {
                webView.reload()
            }
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(sites, key = { it.id }) { site ->
                    SectionChip(
                        text = site.label,
                        selected = site.id == currentId,
                        onClick = {
                            currentId = site.id
                            challengedHost = null
                            // A different site starts clean: no cookies, no storage, no cache.
                            val previous = runCatching { java.net.URI(webView.url ?: "").host }
                                .getOrNull()
                            if (previous == null || !container.settings.siteCookiesAllowed(previous)) {
                                runCatching { android.webkit.CookieManager.getInstance().removeAllCookies(null) }
                                runCatching { android.webkit.WebStorage.getInstance().deleteAllData() }
                                webView.clearCache(true)
                                webView.clearFormData()
                            }
                            webView.loadUrl(site.url)
                        },
                    )
                }
            }
            ChromeButton(Icons.Filled.Settings, R.string.sites_manage, true) {
                managing = true
            }
        }
        challengedHost?.let { host ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.fill)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.browser_private_note),
                    color = colors.mute,
                    fontSize = 11.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.browser_remember),
                    color = colors.on,
                    fontSize = 11.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.acc)
                        .tapClickable {
                            container.settings.allowSiteCookies(host, true)
                            challengedHost = null
                            webView.reload()
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
        if (loading) {
            LinearProgressIndicator(
                progress = { progress },
                color = colors.acc,
                modifier = Modifier.fillMaxWidth().height(2.dp),
            )
        }
        if (sites.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.sites_empty),
                    color = colors.mute,
                    fontSize = 14.sp,
                    fontFamily = IosFonts,
                )
                Text(
                    text = stringResource(R.string.sites_add),
                    color = colors.on,
                    fontSize = 14.sp,
                    fontFamily = IosFonts,
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .clip(CircleShape)
                        .background(colors.acc)
                        .tapClickable { managing = true }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        } else {
            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    if (managing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f))
                .tapClickable { managing = false },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(modifier = Modifier.fillMaxHeight(0.7f)) {
                SiteManagerSheet(
                    sites = sites,
                    desktop = desktop,
                    onDesktopChange = { value ->
                        desktop = value
                        container.settings.desktopSites = value
                    },
                    onSitesChange = { next ->
                        sites = next
                        store.save(next)
                        if (next.none { it.id == currentId }) {
                            currentId = next.firstOrNull()?.id
                            next.firstOrNull()?.let { webView.loadUrl(it.url) }
                        }
                    },
                    onDismiss = { managing = false },
                )
            }
        }
    }
}

@Composable
private fun ChromeButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = sitaraColors()
    Icon(
        imageVector = icon,
        contentDescription = stringResource(contentDescription),
        tint = if (enabled) colors.ink else colors.mute.copy(alpha = 0.4f),
        modifier = Modifier
            .clip(CircleShape)
            .tapClickable { if (enabled) onClick() }
            .padding(8.dp)
            .size(20.dp),
    )
}

@Composable
private fun SectionChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = sitaraColors()
    Text(
        text = text,
        color = if (selected) colors.on else colors.ink,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        fontFamily = IosFonts,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.acc else colors.fill)
            .tapClickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/**
 * Third-party ad and tracker hosts only. The site's own host and its media CDNs are never
 * blocked, and neither are the page's own scripts.
 */
object AdBlock {

    private val blocked = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "exoclick.com", "exosrv.com", "exdynsrv.com", "juicyads.com", "juicyads.net",
        "trafficjunky.net", "trafficjunky.com", "popads.net", "popcash.net",
        "propellerads.com", "onclckds.com", "clickadu.com", "hilltopads.net",
        "adsterra.com", "adnxs.com", "rubiconproject.com", "pubmatic.com",
        "criteo.com", "scorecardresearch.com", "quantserve.com",
        "google-analytics.com", "googletagmanager.com", "hotjar.com",
        "mgid.com", "revcontent.com", "taboola.com", "outbrain.com",
        "adsco.re", "tsyndicate.com", "adspyglass.com", "adnium.com",
    )

    private val allowedSuffixes = listOf(
        "xvideos.com", "xvideos-cdn.com", "xnxx.com", "xnxx-cdn.com",
        "pornhub.com", "phncdn.com",
    )

    fun shouldBlock(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull() ?: return false
        if (allowedSuffixes.any { host == it || host.endsWith("." + it) }) return false
        return blocked.any { host == it || host.endsWith("." + it) }
    }

    fun empty(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", java.io.ByteArrayInputStream(ByteArray(0)))
}
