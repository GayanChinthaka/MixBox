package com.pokerlanka.mixbox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.launcherApp

private fun <T> List<T>.cycle(current: Int, delta: Int) = ((current + delta) % size + size) % size

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    onBack: () -> Unit,
    onPickWallpaper: () -> Unit,
    onHiddenApps: () -> Unit,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val images = LocalContext.current.launcherApp.images
    val first = remember { FocusRequester() }
    var confirmReset by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    // Wallpaper choices: the gradients, plus the picked image once there is one.
    val wpIds = Gradients.map { it.id } + if (images.hasWallpaperImage()) listOf(LauncherSettings.WALLPAPER_IMAGE) else emptyList()
    val wpIndex = wpIds.indexOf(settings.wallpaper).coerceAtLeast(0)
    val wpName = if (settings.wallpaper == LauncherSettings.WALLPAPER_IMAGE) "Your image" else gradientFor(settings.wallpaper).name
    fun setWp(delta: Int) = update { it.copy(wallpaper = wpIds[wpIds.cycle(wpIndex, delta)]) }
    fun dim(delta: Int) = update { it.copy(dim = (it.dim + delta * 5).coerceIn(0, 80)) }
    fun blur(delta: Int) = update { it.copy(blur = (it.blur + delta * 2).coerceIn(0, 20)) }
    fun card(delta: Int) = update { it.copy(cardSize = CardSize.entries.cycle(it.cardSize, delta)) }
    fun accent(delta: Int) = update { it.copy(accent = Accents.cycle(it.accent, delta)) }
    val toggleLabels = { update { it.copy(showLabels = !it.showLabels) } }

    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f))
        Column(
            Modifier.width(620.dp).fillMaxHeight().background(Pal.bg.copy(alpha = 0.88f)).padding(horizontal = 40.dp, vertical = 27.dp),
        ) {
            Text("Launcher settings", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
            Text("Left and right change a value. Back returns home.", fontSize = 15.sp, color = Pal.textDim, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                item { Section("Look") }
                item {
                    MenuRow(Modifier.focusRequester(first), onClick = { setWp(1) }, onLeft = { setWp(-1) }, onRight = { setWp(1) }) {
                        RowText("Wallpaper", wpName, arrows = true)
                    }
                }
                item { MenuRow(onClick = onPickWallpaper) { RowText("Pick wallpaper image…") } }
                item { MenuRow(onClick = { dim(1) }, onLeft = { dim(-1) }, onRight = { dim(1) }) { RowText("Dim", "${settings.dim}%", arrows = true) } }
                item {
                    MenuRow(onClick = { blur(1) }, onLeft = { blur(-1) }, onRight = { blur(1) }) {
                        RowText("Blur (image wallpaper)", if (settings.blur == 0) "Off" else "${settings.blur}", arrows = true)
                    }
                }
                item {
                    MenuRow(onClick = { accent(1) }, onLeft = { accent(-1) }, onRight = { accent(1) }) {
                        Text("Accent colour", fontSize = 18.sp, modifier = Modifier.weight(1f))
                        Box(Modifier.size(18.dp).background(Accents[settings.accent.coerceIn(0, Accents.lastIndex)], CircleShape))
                        Text("‹  ${AccentNames[settings.accent.coerceIn(0, Accents.lastIndex)]}  ›", fontSize = 18.sp, color = Pal.textDim)
                    }
                }
                item { Section("Cards") }
                item {
                    MenuRow(onClick = { card(1) }, onLeft = { card(-1) }, onRight = { card(1) }) {
                        RowText("Card size", CardSize.entries[settings.cardSize.coerceIn(0, 2)].label, arrows = true)
                    }
                }
                item {
                    MenuRow(onClick = toggleLabels, onLeft = toggleLabels, onRight = toggleLabels) {
                        RowText("App labels", if (settings.showLabels) "On" else "Off", arrows = true)
                    }
                }
                item { Section("Apps") }
                item { MenuRow(onClick = onHiddenApps) { RowText("Hidden apps", "${settings.hidden.size}") } }
                item { MenuRow(onClick = { confirmReset = true }) { RowText("Reset to default") } }
                item {
                    Text("MixBox 1.0.0 · no ads · no tracking", fontSize = 14.sp, color = Pal.textDim, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
    }

    if (confirmReset) {
        val yes = remember { FocusRequester() }
        Dialog(onDismissRequest = { confirmReset = false }) {
            Column(
                Modifier.width(460.dp).background(Pal.surface, RoundedCornerShape(16.dp)).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Reset everything?", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
                Text("Favourites, order, names, hidden apps, banners and wallpaper go back to the defaults.", fontSize = 16.sp, color = Pal.textDim)
                MenuRow(onClick = { confirmReset = false }) { RowText("Cancel") }
                MenuRow(Modifier.focusRequester(yes), onClick = {
                    settings.banners.values.forEach(images::deleteBanner)
                    images.deleteWallpaper()
                    update { LauncherSettings(seeded = false) }
                    confirmReset = false
                }) { RowText("Reset", null) }
            }
        }
        LaunchedEffect(Unit) { runCatching { yes.requestFocus() } }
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
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f))
        Column(Modifier.width(620.dp).fillMaxHeight().background(Pal.bg.copy(alpha = 0.88f)).padding(horizontal = 40.dp, vertical = 27.dp)) {
            Text("Hidden apps", fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
            Text("OK shows the app again.", fontSize = 15.sp, color = Pal.textDim, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            if (hidden.isEmpty()) {
                Text("No hidden apps.", fontSize = 18.sp, color = Pal.textDim)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(hidden, key = { it.packageName }) { app ->
                        val m = if (app == hidden.first()) Modifier.focusRequester(first) else Modifier
                        MenuRow(m, onClick = { update { s -> s.copy(hidden = s.hidden - app.packageName) } }) {
                            RowText(settings.labelFor(app), "Show")
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(hidden.size) { runCatching { first.requestFocus() } }
}

