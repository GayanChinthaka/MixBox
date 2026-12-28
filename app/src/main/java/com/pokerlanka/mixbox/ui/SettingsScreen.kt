package com.pokerlanka.mixbox.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.R
import com.pokerlanka.mixbox.home.HomeButtonService
import com.pokerlanka.mixbox.launcherApp

private val PhotoHours = listOf(1, 3, 6, 24)

private fun hoursName(hours: Int) = when (hours) {
    1 -> "Every hour"
    24 -> "Every day"
    else -> "Every $hours hours"
}

/** Only the user can turn on an accessibility service, in the TV's own settings. */
private fun Context.openHomeButtonSetting() {
    Toast.makeText(this, "Turn on “${getString(R.string.home_button)}” here", Toast.LENGTH_LONG).show()
    startSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), fallback = Intent(Settings.ACTION_SETTINGS), newTask = false)
}

private fun <T> List<T>.cycle(current: Int, delta: Int) = ((current + delta) % size + size) % size

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    onBack: () -> Unit,
    onPickWallpaper: () -> Unit,
    onHiddenApps: () -> Unit,
    onCustomize: () -> Unit,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val ctx = LocalContext.current
    val images = ctx.launcherApp.images
    val first = remember { FocusRequester() }
    val homeButton by remember { HomeButtonService.watch(ctx) }.collectAsStateWithLifecycle(remember { HomeButtonService.isOn(ctx) })
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    var confirmReset by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    // Wallpaper choices: the gradients, the picked image once there is one, and the online photos.
    val wpIds = remember {
        Gradients.map { it.id } + listOfNotNull(LauncherSettings.WALLPAPER_IMAGE.takeIf { images.pickedFile.exists() }, LauncherSettings.WALLPAPER_ONLINE)
    }
    val online = settings.wallpaper == LauncherSettings.WALLPAPER_ONLINE
    val wpIndex = wpIds.indexOf(settings.wallpaper).coerceAtLeast(0)
    val wpName = when (settings.wallpaper) {
        LauncherSettings.WALLPAPER_IMAGE -> "Your image"
        LauncherSettings.WALLPAPER_ONLINE -> "Online photos"
        else -> gradientFor(settings.wallpaper).name
    }
    fun setWp(delta: Int) = update { it.copy(wallpaper = wpIds[wpIds.cycle(wpIndex, delta)]) }
    fun blur(delta: Int) = update { it.copy(blur = (it.blur + delta * 2).coerceIn(0, 20)) }

    fun hours(delta: Int) = update { it.copy(onlineHours = PhotoHours[PhotoHours.cycle(PhotoHours.indexOf(it.onlineHours).coerceAtLeast(0), delta)]) }

    val toggleLabels = { update { it.copy(showLabels = !it.showLabels) } }
    val toggleSpeedUnit = { update { it.copy(speedInBits = !it.speedInBits) } }

    SidePanel("Launcher settings", "Left and right change a value. Back returns home.") {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            item { Section("Look") }
            item {
                MenuRow(Modifier.focusRequester(first), onClick = { setWp(1) }, onLeft = { setWp(-1) }, onRight = { setWp(1) }) {
                    RowText("Wallpaper", wpName, arrows = true)
                }
            }
            if (online) {
                item {
                    MenuRow(onClick = { hours(1) }, onLeft = { hours(-1) }, onRight = { hours(1) }) {
                        RowText("New photo", hoursName(settings.onlineHours), arrows = true)
                    }
                }
                item {
                    val credit = settings.onlineCredit.ifEmpty { "The first photo is on its way. It needs the internet." }
                    Text(credit, fontSize = 14.sp, color = Pal.textDim, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
            item { MenuRow(onClick = onPickWallpaper) { RowText("Pick wallpaper image…") } }
            item {
                MenuRow(onClick = { blur(1) }, onLeft = { blur(-1) }, onRight = { blur(1) }) {
                    RowText("Blur (photos)", if (settings.blur == 0) "Off" else "${settings.blur}", arrows = true)
                }
            }
            item {
                MenuRow(onClick = toggleLabels, onLeft = toggleLabels, onRight = toggleLabels) {
                    RowText("App names", if (settings.showLabels) "On" else "Off", arrows = true)
                }
            }
            item {
                MenuRow(onClick = toggleSpeedUnit, onLeft = toggleSpeedUnit, onRight = toggleSpeedUnit) {
                    RowText("Network speed", if (settings.speedInBits) "Mbps (bits)" else "KB/s (bytes)", arrows = true)
                }
            }
            item { Section("Home and apps") }
            item {
                MenuRow(onClick = { if (homeButton) HomeButtonService.turnOff(ctx) else ctx.openHomeButtonSetting() }) {
                    RowText("Home button opens MixBox", if (homeButton) "On" else "Turn on…")
                }
            }
            item { MenuRow(onClick = onCustomize) { RowText("Customize Home") } }
            // Apps can no longer be hidden. This is only for apps that were hidden in an older version.
            if (settings.hidden.isNotEmpty()) item { MenuRow(onClick = onHiddenApps) { RowText("Hidden apps", "${settings.hidden.size}") } }
            item { MenuRow(onClick = { confirmReset = true }) { RowText("Reset to default") } }
            item {
                Text("MixBox $version · no ads · no tracking", fontSize = 14.sp, color = Pal.textDim, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }

    if (confirmReset) {
        val cancel = remember { FocusRequester() }
        Dialog(onDismissRequest = { confirmReset = false }) {
            Column(
                Modifier.width(460.dp).background(Pal.surface, RoundedCornerShape(16.dp)).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Reset everything?", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
                Text("Favourites, Home rows, their order, hidden apps and wallpaper go back to the defaults.", fontSize = 16.sp, color = Pal.textDim)
                MenuRow(Modifier.focusRequester(cancel), onClick = { confirmReset = false }) { RowText("Cancel") }
                MenuRow(onClick = {
                    images.deleteWallpapers()
                    update { LauncherSettings(seeded = false) }
                    confirmReset = false
                }) { RowText("Reset") }
            }
        }
        LaunchedEffect(Unit) { runCatching { cancel.requestFocus() } }
    }

    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

@Composable
private fun Section(title: String) {
    Text(title.uppercase(), fontSize = 14.sp, color = LocalAccent.current, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, start = 4.dp))
}

@Composable
fun HiddenAppsScreen(apps: List<AppEntry>, settings: LauncherSettings, onBack: () -> Unit, update: ((LauncherSettings) -> LauncherSettings) -> Unit) {
    BackHandler(onBack = onBack)
    val hidden = apps.filter { it.packageName in settings.hidden }
    val first = remember { FocusRequester() }
    SidePanel("Hidden apps", "OK shows the app again.") {
        if (hidden.isEmpty()) {
            Text("No hidden apps.", fontSize = 18.sp, color = Pal.textDim)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(hidden, key = { it.packageName }) { app ->
                    val m = if (app == hidden.first()) Modifier.focusRequester(first) else Modifier
                    MenuRow(m, onClick = { update { s -> s.copy(hidden = s.hidden - app.packageName) } }) {
                        RowText(app.label, "Show")
                    }
                }
            }
        }
    }
    LaunchedEffect(hidden.size) { runCatching { first.requestFocus() } }
}

