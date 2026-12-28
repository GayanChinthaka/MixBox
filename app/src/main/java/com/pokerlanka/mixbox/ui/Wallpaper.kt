package com.pokerlanka.mixbox.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.launcherApp

data class Gradient(val id: String, val name: String, val colors: List<Color>, val accent: Color)

val Gradients = listOf(
    Gradient("g0", "Midnight", listOf(Color(0xFF16213A), Color(0xFF111827), Color(0xFF1C1830)), Color(0xFF63B3ED)),
    Gradient("g1", "Deep sea", listOf(Color(0xFF0B2A3A), Color(0xFF0D2230), Color(0xFF071318)), Color(0xFF4FD1C5)),
    Gradient("g2", "Aubergine", listOf(Color(0xFF2B1638), Color(0xFF1E1129), Color(0xFF110A17)), Color(0xFFB794F4)),
    Gradient("g3", "Forest", listOf(Color(0xFF15301F), Color(0xFF102318), Color(0xFF09120D)), Color(0xFF9AE6B4)),
    Gradient("g4", "Ember", listOf(Color(0xFF3A1D14), Color(0xFF241410), Color(0xFF110A08)), Color(0xFFF6AD55)),
)

fun gradientFor(id: String) = Gradients.firstOrNull { it.id == id } ?: Gradients[0]

/** The accent colour follows the wallpaper. */
fun accentFor(settings: LauncherSettings): Color = when {
    settings.wallpaper == LauncherSettings.WALLPAPER_IMAGE && settings.wallpaperAccent != 0 -> Color(settings.wallpaperAccent)
    settings.wallpaper == LauncherSettings.WALLPAPER_ONLINE && settings.onlineAccent != 0 -> Color(settings.onlineAccent)
    else -> gradientFor(settings.wallpaper).accent
}

/** The wallpaper behind everything. A new picture fades in over the old one. Until the first picture is ready, a gradient shows. */
@Composable
fun Wallpaper(settings: LauncherSettings) {
    val app = LocalContext.current.launcherApp
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    val kind = settings.wallpaper
    val version = when (kind) {
        LauncherSettings.WALLPAPER_IMAGE -> settings.wallpaperVersion
        LauncherSettings.WALLPAPER_ONLINE -> settings.onlineAt
        else -> 0
    }
    LaunchedEffect(kind, version, settings.blur) {
        image = when (kind) {
            LauncherSettings.WALLPAPER_IMAGE -> app.images.loadWallpaper(app.images.pickedFile, settings.blur)
            LauncherSettings.WALLPAPER_ONLINE -> app.images.loadWallpaper(app.images.onlineFile, settings.blur)
            else -> null
        }
    }
    if (kind == LauncherSettings.WALLPAPER_ONLINE) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { app.online.run() } }
    }
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(gradientFor(kind).colors))) {
        Crossfade(image, animationSpec = tween(700), label = "wallpaper") { img ->
            // The shade is only over photos, so that white text stays readable. The gradients are dark already.
            if (img != null) Image(
                img, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                colorFilter = PhotoShade,
            )
        }
    }
}

private val PhotoShade = ColorFilter.tint(Color.Black.copy(alpha = 0.3f), BlendMode.SrcAtop)
