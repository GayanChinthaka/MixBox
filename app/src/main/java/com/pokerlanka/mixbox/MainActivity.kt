package com.pokerlanka.mixbox

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.ui.HiddenAppsScreen
import com.pokerlanka.mixbox.ui.HomeScreen
import com.pokerlanka.mixbox.ui.ImagePicker
import com.pokerlanka.mixbox.ui.Page
import com.pokerlanka.mixbox.ui.Pal
import com.pokerlanka.mixbox.ui.MixBoxTheme
import com.pokerlanka.mixbox.ui.SettingsScreen
import com.pokerlanka.mixbox.ui.Wallpaper
import com.pokerlanka.mixbox.ui.accentFor

class MainActivity : ComponentActivity() {
    private val homeSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LauncherRoot(homeSignal.intValue) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed while the launcher is already open.
        if (intent.action == Intent.ACTION_MAIN) homeSignal.intValue++
    }

    override fun onResume() {
        super.onResume()
        launcherApp.apps.refresh(debounce = true)
    }
}

private sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data object Hidden : Screen
    data object PickWallpaper : Screen
    data class PickBanner(val app: AppEntry) : Screen
}

/** Apps to pin on the first start, if they are installed. */
private val DefaultFavorites = listOf(
    "com.google.android.youtube.tv", "com.netflix.ninja", "com.amazon.amazonvideo.livingroom",
    "com.disney.disneyplus", "com.google.android.youtube.tvmusic", "com.spotify.tv.android", "org.xbmc.kodi",
)

@Composable
private fun LauncherRoot(homeSignal: Int) {
    val app = LocalContext.current.launcherApp
    val scope = rememberCoroutineScope()
    val settings by app.prefs.settings.collectAsStateWithLifecycle(initialValue = null)
    val apps by app.apps.apps.collectAsStateWithLifecycle()
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var lastFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    val update: ((LauncherSettings) -> LauncherSettings) -> Unit = { t -> scope.launch { app.prefs.update(t) } }

    LaunchedEffect(homeSignal) { if (homeSignal > 0) screen = Screen.Home }

    val s = settings
    val list = apps
    // Tells Android (and `adb logcat | grep "Fully drawn"`) when the home screen has real content.
    ReportDrawnWhen { s != null && list != null }
    if (s == null || list == null) {
        Box(Modifier.fillMaxSize().background(Pal.bg))
        return
    }
    LaunchedEffect(s.seeded, list) {
        if (!s.seeded) {
            val installed = list.map { it.packageName }.toSet()
            val picks = DefaultFavorites.filter { it in installed }
                .ifEmpty { list.filter { it.leanback && it.packageName != "com.android.vending" }.take(4).map { it.packageName } }
            update { it.copy(seeded = true, favorites = picks) }
        }
    }

    MixBoxTheme(accentFor(s)) {
        Box(Modifier.fillMaxSize()) {
            Wallpaper(s)
            when (val sc = screen) {
                Screen.Home -> HomeScreen(
                    apps = list,
                    settings = s,
                    homeSignal = homeSignal,
                    page = page,
                    onPage = { page = it },
                    lastFocus = lastFocus,
                    onLastFocus = { lastFocus = it },
                    onOpenSettings = { screen = Screen.Settings },
                    onPickBanner = { screen = Screen.PickBanner(it) },
                    update = update,
                )
                Screen.Settings -> SettingsScreen(
                    settings = s,
                    onBack = { screen = Screen.Home },
                    onPickWallpaper = { screen = Screen.PickWallpaper },
                    onHiddenApps = { screen = Screen.Hidden },
                    update = update,
                )
                Screen.Hidden -> HiddenAppsScreen(list, s, onBack = { screen = Screen.Settings }, update = update)
                Screen.PickWallpaper -> ImagePicker(
                    title = "Choose a wallpaper",
                    onBack = { screen = Screen.Settings },
                    onPicked = { uri ->
                        val accent = app.images.importWallpaper(uri)
                        if (accent != null) app.prefs.update {
                            it.copy(wallpaper = LauncherSettings.WALLPAPER_IMAGE, wallpaperVersion = System.currentTimeMillis(), wallpaperAccent = accent)
                        }
                        accent != null
                    },
                )
                is Screen.PickBanner -> ImagePicker(
                    title = "Banner for ${s.labelFor(sc.app)}",
                    onBack = { screen = Screen.Home },
                    onPicked = { uri ->
                        val name = app.images.importBanner(sc.app.packageName, uri)
                        if (name != null) app.prefs.update { it.copy(banners = it.banners + (sc.app.packageName to name)) }
                        name != null
                    },
                )
            }
        }
    }
}
