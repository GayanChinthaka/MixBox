package com.pokerlanka.mixbox

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.data.TvRowsRepository
import com.pokerlanka.mixbox.ui.AddAppsScreen
import com.pokerlanka.mixbox.ui.CustomizeScreen
import com.pokerlanka.mixbox.ui.startSafely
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
        launcherApp.tvRows.refresh()
    }
}

private sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data object Hidden : Screen
    data object PickWallpaper : Screen
    data object AddApps : Screen
    data class Customize(val from: Screen) : Screen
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
    val tvRows by app.tvRows.rows.collectAsStateWithLifecycle()
    val askForRows by app.tvRows.askForRows.collectAsStateWithLifecycle()
    val allowRows = rememberAllowRows()
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var lastFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf(Page.HOME) }
    val update: ((LauncherSettings) -> LauncherSettings) -> Unit = { t -> scope.launch { app.prefs.update(t) } }

    // On Home itself, HomeScreen moves the focus. From another screen, Home must open at its first favourite too.
    LaunchedEffect(homeSignal) {
        if (homeSignal > 0 && screen != Screen.Home) {
            page = Page.HOME
            lastFocus = null
            screen = Screen.Home
        }
    }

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
            when (val shown = screen) {
                Screen.Home -> HomeScreen(
                    apps = list,
                    tvRows = tvRows.orEmpty(),
                    askForRows = askForRows,
                    settings = s,
                    homeSignal = homeSignal,
                    page = page,
                    onPage = { page = it },
                    lastFocus = lastFocus,
                    onLastFocus = { lastFocus = it },
                    onOpenSettings = { screen = Screen.Settings },
                    onAddApps = { screen = Screen.AddApps },
                    onAllowRows = allowRows,
                    onCustomize = { screen = Screen.Customize(Screen.Home) },
                    update = update,
                )
                Screen.Settings -> SettingsScreen(
                    settings = s,
                    onBack = { screen = Screen.Home },
                    onPickWallpaper = { screen = Screen.PickWallpaper },
                    onHiddenApps = { screen = Screen.Hidden },
                    onCustomize = { screen = Screen.Customize(Screen.Settings) },
                    update = update,
                )
                Screen.Hidden -> HiddenAppsScreen(list, s, onBack = { screen = Screen.Settings }, update = update)
                Screen.AddApps -> AddAppsScreen(list, s, onBack = { screen = Screen.Home }, update = update)
                is Screen.Customize -> CustomizeScreen(tvRows.orEmpty(), s, askForRows, onAllow = allowRows, onBack = { screen = shown.from }, update = update)
                Screen.PickWallpaper -> ImagePicker(
                    title = "Choose a wallpaper",
                    onBack = { screen = Screen.Settings },
                    onPicked = { uri ->
                        val accent = app.images.importImage(uri, app.images.pickedFile)
                        if (accent != null) app.prefs.update {
                            it.copy(wallpaper = LauncherSettings.WALLPAPER_IMAGE, wallpaperVersion = System.currentTimeMillis(), wallpaperAccent = accent)
                        }
                        accent != null
                    },
                )
            }
        }
    }
}

/** Asks for permission to read the rows that apps publish. When Android no longer asks, opens MixBox's app info instead. */
@Composable
private fun rememberAllowRows(): () -> Unit {
    val ctx = LocalContext.current
    var askedAt by remember { mutableLongStateOf(0L) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            ctx.launcherApp.tvRows.refresh()
        } else if (SystemClock.elapsedRealtime() - askedAt < 400) {
            // An answer this fast means that no question was shown.
            ctx.startSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${ctx.packageName}".toUri()), newTask = false)
        }
    }
    return {
        askedAt = SystemClock.elapsedRealtime()
        launcher.launch(TvRowsRepository.PERMISSION)
    }
}
