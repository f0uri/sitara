package com.youssef.sitara.ui

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.youssef.sitara.data.AppContainer
import com.youssef.sitara.data.store.SettingsStore
import com.youssef.sitara.ui.browse.BrowseScreen
import com.youssef.sitara.ui.components.BottomTabBar
import com.youssef.sitara.ui.components.SitaraTab
import com.youssef.sitara.ui.gate.GateScreen
import com.youssef.sitara.ui.feed.FeedScreen
import com.youssef.sitara.ui.home.HomeScreen
import com.youssef.sitara.ui.library.LibraryScreen
import com.youssef.sitara.ui.player.PlayerScreen
import com.youssef.sitara.ui.settings.SettingsScreen
import com.youssef.sitara.ui.theme.SitaraTheme
import com.youssef.sitara.data.MiniPlayer
import com.youssef.sitara.ui.player.MiniPlayerHost
import com.youssef.sitara.ui.browser.BrowserModeScreen
import com.youssef.sitara.ui.theme.sitaraColors
import com.youssef.sitara.util.LocaleHelper

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as com.youssef.sitara.SitaraApplication).container
        applyDiscreetMode(container.settings.discreetMode)
        setContent {
            SitaraApp(container)
        }
    }

    override fun onResume() {
        super.onResume()
        val container = (application as com.youssef.sitara.SitaraApplication).container
        applyDiscreetMode(container.settings.discreetMode)
    }

    /**
     * FLAG_SECURE is the whole of discreet mode: the recent-apps thumbnail shows the app's
     * background instead of the last frame, and screenshots and screen recordings come out
     * black. Both are the point — a glance at the phone tells nobody what is on it.
     */
    private fun applyDiscreetMode(enabled: Boolean) {
        if (enabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

@Composable
fun SitaraApp(container: AppContainer) {
    var theme by remember { mutableStateOf(container.settings.theme) }
    val dark = when (theme) {
        SettingsStore.THEME_LIGHT -> false
        SettingsStore.THEME_DARK -> true
        else -> isSystemInDarkTheme()
    }
    SitaraTheme(darkTheme = dark) {
        var gateAccepted by remember { mutableStateOf(container.settings.gateAccepted) }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = sitaraColors().bg
        ) {
            if (!gateAccepted) {
                GateScreen(
                    onAccept = {
                        container.settings.gateAccepted = true
                        gateAccepted = true
                    }
                )
            } else {
                MainNavigation(
                    container = container,
                    onThemeChange = { theme = it },
                    onGateReset = { gateAccepted = false }
                )
            }
        }
    }

}

private const val ROUTE_HOME = "home"
private const val ROUTE_BROWSE = "browse?category={category}"
private const val ROUTE_LIBRARY = "library"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_PLAYER = "player/{id}"
private const val ROUTE_FEED = "feed"
private const val ROUTE_TUBE = "tube/{url}"
private const val ROUTE_BROWSER = "browser"

@Composable
private fun MainNavigation(
    container: AppContainer,
    onThemeChange: (String) -> Unit,
    onGateReset: () -> Unit,
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: ROUTE_HOME
    val onTab = route == ROUTE_HOME || route.startsWith("browse") || route == ROUTE_LIBRARY ||
        route == ROUTE_FEED || route == ROUTE_BROWSER

    fun openPlayer(id: Long) = nav.navigate("player/$id")

    fun openTube(url: String) = nav.navigate("tube/${android.net.Uri.encode(url)}")

    /** The next item in the list replaces the player, so Back still leaves the player. */
    fun playNextInPlace(route: String) = nav.navigate(route) {
        launchSingleTop = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = sitaraColors().bg,
        bottomBar = {
            if (onTab) {
                Box(modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)) {
                    BottomTabBar(
                        current = when {
                            route.startsWith("browse") -> SitaraTab.BROWSE
                            route == ROUTE_FEED -> SitaraTab.FEED
                            route == ROUTE_LIBRARY -> SitaraTab.LIBRARY
                            route == ROUTE_BROWSER -> SitaraTab.BROWSER
                            else -> SitaraTab.HOME
                        },
                        onTabSelected = { tab ->
                            val target = when (tab) {
                                SitaraTab.HOME -> ROUTE_HOME
                                SitaraTab.BROWSE -> "browse"
                                SitaraTab.FEED -> ROUTE_FEED
                                SitaraTab.LIBRARY -> ROUTE_LIBRARY
                                SitaraTab.BROWSER -> ROUTE_BROWSER
                            }
                            nav.navigate(target) {
                                popUpTo(ROUTE_HOME) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = ROUTE_HOME,
            modifier = Modifier
                .padding(padding)
                .background(sitaraColors().bg)
        ) {
            composable(ROUTE_HOME) {
                HomeScreen(
                    container = container,
                    onOpen = { id -> openPlayer(id) },
                    onSearch = { nav.navigate("browse") { launchSingleTop = true } },
                    onCategory = { slug -> nav.navigate("browse?category=$slug") { launchSingleTop = true } },
                    onSettings = { nav.navigate(ROUTE_SETTINGS) }
                )
            }
            composable(ROUTE_BROWSE) { entry ->
                BrowseScreen(
                    container = container,
                    initialCategory = entry.arguments?.getString("category"),
                    onOpen = { id -> openPlayer(id) },
                    onOpenUrl = { url -> openTube(url) },
                )
            }
            composable(ROUTE_FEED) {
                FeedScreen(
                    container = container,
                    onOpen = { url -> openTube(url) }
                )
            }
            composable(ROUTE_TUBE) { entry ->
                PlayerScreen(
                    container = container,
                    videoId = 0L,
                    pageUrl = entry.arguments?.getString("url"),
                    onBack = { nav.popBackStack() },
                    onNext = { id -> playNextInPlace("player/$id") },
                    onNextUrl = { url -> playNextInPlace("tube/${android.net.Uri.encode(url)}") },
                )
            }
            composable(ROUTE_BROWSER) {
                BrowserModeScreen(
                    container = container,
                    onOpenVideo = { url -> openTube(url) },
                    onLeave = { nav.navigate(ROUTE_HOME) { launchSingleTop = true } },
                )
            }
            composable(ROUTE_LIBRARY) {
                LibraryScreen(
                    container = container,
                    onOpen = { id -> openPlayer(id) },
                    onSettings = { nav.navigate(ROUTE_SETTINGS) }
                )
            }
            composable(ROUTE_SETTINGS) {
                SettingsScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    onThemeChange = onThemeChange,
                    onGateReset = onGateReset
                )
            }
            composable(
                route = ROUTE_PLAYER,
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                PlayerScreen(
                    container = container,
                    videoId = entry.arguments?.getLong("id") ?: 0L,
                    pageUrl = null,
                    onBack = { nav.popBackStack() },
                    onNext = { id -> playNextInPlace("player/$id") },
                    onNextUrl = { url -> playNextInPlace("tube/${android.net.Uri.encode(url)}") },
                )
            }
        }
    }

    val mini by MiniPlayer.session.collectAsState()
    mini?.let { session ->
        MiniPlayerHost(
            session = session,
            onOpen = { open ->
                MiniPlayer.stop()
                val target = open.pageUrl
                if (target != null) {
                    nav.navigate("tube/${android.net.Uri.encode(target)}") { launchSingleTop = true }
                } else {
                    nav.navigate("player/${open.videoId}") { launchSingleTop = true }
                }
            },
            onClose = { MiniPlayer.stop() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 88.dp),
        )
    }
    }
}
