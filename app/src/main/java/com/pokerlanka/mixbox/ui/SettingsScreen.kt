package com.pokerlanka.mixbox.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.R
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.home.HomeButtonService
import com.pokerlanka.mixbox.image.OnlineWallpaper
import com.pokerlanka.mixbox.launcherApp

private val PhotoHours = listOf(1, 3, 6, 12, 24)

private fun hoursName(hours: Int) = when (hours) {
    1 -> "Every hour"
    24 -> "Every day"
    else -> "Every $hours hours"
}

private fun <T> List<T>.cycle(current: Int, delta: Int) = ((current + delta) % size + size) % size

@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    onBack: () -> Unit,
    onHiddenApps: () -> Unit,
    onCustomize: () -> Unit,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val ctx = LocalContext.current
    val app = ctx.launcherApp
    val first = remember { FocusRequester() }
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    var confirmReset by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    val togglePhotos = { update { it.copy(photos = !it.photos) } }
    fun hours(delta: Int) = update { it.copy(onlineHours = PhotoHours[PhotoHours.cycle(PhotoHours.indexOf(it.onlineHours).coerceAtLeast(0), delta)]) }
    val toggleSpeedUnit = { update { it.copy(speedInBits = !it.speedInBits) } }

    SidePanel("Launcher settings") {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(bottom = 27.dp)) {
            item { Section("Wallpaper") }
            item {
                MenuRow(Modifier.focusRequester(first), onClick = togglePhotos, onLeft = togglePhotos, onRight = togglePhotos) {
                    RowText("Background", if (settings.photos) "Photos" else "Gradient", arrows = true)
                }
            }
            if (settings.photos) {
                item {
                    MenuRow(onClick = { hours(1) }, onLeft = { hours(-1) }, onRight = { hours(1) }) {
                        RowText("Change photo", hoursName(settings.onlineHours), arrows = true)
                    }
                }
                item {
                    val state by app.online.state.collectAsStateWithLifecycle()
                    MenuRow(onClick = app.online::next) {
                        val value = when (state) {
                            OnlineWallpaper.State.IDLE -> null
                            OnlineWallpaper.State.LOADING -> "Loading…"
                            OnlineWallpaper.State.FAILED -> "Did not load"
                        }
                        RowText("Next photo", value, about = settings.onlineCredit.ifEmpty { "The first photo is on its way. It needs the internet." })
                    }
                }
                item { BlurTiles(settings.blur, photo = settings.onlineAt) { level -> update { it.copy(blur = level) } } }
            } else {
                item { GradientTiles(settings.gradient) { id -> update { it.copy(gradient = id) } } }
            }
            item { Section("Display") }
            item { SwitchRow("App names", settings.showLabels) { update { it.copy(showLabels = !it.showLabels) } } }
            item {
                MenuRow(onClick = toggleSpeedUnit, onLeft = toggleSpeedUnit, onRight = toggleSpeedUnit) {
                    RowText("Network speed", if (settings.speedInBits) "Mbps" else "KB/s", arrows = true)
                }
            }
            item { Section("Home") }
            item { HomeButtonRow() }
            item { MenuRow(onClick = onCustomize) { RowText("Customize Home", "›") } }
            // Apps can no longer be hidden. This is only for apps that were hidden in an older version.
            if (settings.hidden.isNotEmpty()) item { MenuRow(onClick = onHiddenApps) { RowText("Hidden apps", "${settings.hidden.size}  ›") } }
            item { MenuRow(onClick = { confirmReset = true }) { RowText("Reset to default") } }
            item {
                Text("MixBox $version · no ads · no tracking", fontSize = 13.sp, color = Pal.textDim, modifier = Modifier.padding(start = 16.dp, top = 12.dp))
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
                    app.images.deletePhoto()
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
    Text(title, fontSize = 14.sp, color = LocalAccent.current, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp))
}

/** The gradients as small pictures. */
@Composable
private fun GradientTiles(chosen: String, onChoose: (String) -> Unit) {
    Tiles(Gradients, { it.id == chosen }, { it.name }, ratio = 1.6f, onChoose = { onChoose(it.id) }) { g ->
        // The gradients are dark. A corner in their highlight colour makes them easy to tell apart.
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(g.colors)).background(Brush.linearGradient(listOf(g.accent.copy(alpha = 0.45f), Color.Transparent))))
    }
}

private fun blurName(level: Int) = when (level) {
    0 -> "Off"
    2 -> "Soft"
    else -> "Strong"
}

/** The blur levels, shown on a part of the photo. [photo] changes when there is a new photo. */
@Composable
private fun BlurTiles(chosen: Int, photo: Long, onChoose: (Int) -> Unit) {
    val images = LocalContext.current.launcherApp.images
    val samples by produceState(emptyList<ImageBitmap>(), photo) { value = images.blurSamples(LauncherSettings.BLURS) }
    Column {
        Text("Blur", fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Pal.text, modifier = Modifier.padding(start = 16.dp, top = 10.dp))
        Tiles(LauncherSettings.BLURS, { it == chosen }, ::blurName, ratio = 2f, onChoose = onChoose) { level ->
            Box(Modifier.fillMaxSize().background(Pal.surfaceHi)) {
                samples.getOrNull(LauncherSettings.BLURS.indexOf(level))?.let {
                    Image(it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
    }
}

/** Pictures next to each other. OK chooses one. */
@Composable
private fun <T> Tiles(items: List<T>, isChosen: (T) -> Boolean, name: (T) -> String, ratio: Float, onChoose: (T) -> Unit, picture: @Composable (T) -> Unit) {
    val current = remember { FocusRequester() }
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRestorer(current).focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { item ->
            val on = isChosen(item)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = { onChoose(item) },
                    modifier = (if (on) Modifier.focusRequester(current) else Modifier).fillMaxWidth().aspectRatio(ratio),
                    shape = ClickableSurfaceDefaults.shape(shape),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                    border = ClickableSurfaceDefaults.border(
                        border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)), shape = shape),
                        focusedBorder = Border(BorderStroke(2.dp, Color.White), shape = shape),
                    ),
                ) {
                    picture(item)
                    if (on) Text(
                        "✓", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.45f), CircleShape).size(24.dp),
                    )
                }
                Text(name(item), fontSize = 12.sp, maxLines = 1, color = if (on) Pal.text else Pal.textDim, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/**
 * Turns [HomeButtonService] on and off. MixBox can do that by itself only with a permission that ADB gives.
 * Without it the TV's own accessibility settings open. A TV that has none, such as the Mi Box, cannot turn the
 * service on again, so there this row does not turn it off either.
 */
@Composable
private fun HomeButtonRow() {
    val ctx = LocalContext.current
    val on by remember { HomeButtonService.watch(ctx) }.collectAsStateWithLifecycle(remember { HomeButtonService.isOn(ctx) })
    val direct = remember { HomeButtonService.canTurnOn(ctx) }
    val tvSetting = remember { HomeButtonService.tvSetting(ctx) }
    val serviceName = stringResource(R.string.home_button)
    val locked = !direct && tvSetting == null
    SwitchRow("Home button opens MixBox", on, about = if (locked) "To change this, first run the ADB command in the README" else null) {
        when {
            locked -> Unit
            on -> HomeButtonService.turnOff(ctx)
            direct -> HomeButtonService.turnOn(ctx)
            tvSetting != null -> {
                Toast.makeText(ctx, "Turn on “$serviceName” here", Toast.LENGTH_LONG).show()
                ctx.startSafely(tvSetting, newTask = false)
            }
        }
    }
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
            LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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

