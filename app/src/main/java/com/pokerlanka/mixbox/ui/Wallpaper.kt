package com.pokerlanka.mixbox.ui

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
fun accentFor(settings: LauncherSettings): Color =
    if (settings.wallpaper == LauncherSettings.WALLPAPER_IMAGE && settings.wallpaperAccent != 0) Color(settings.wallpaperAccent)
    else gradientFor(settings.wallpaper).accent

@Composable
fun Wallpaper(settings: LauncherSettings) {
    val images = LocalContext.current.launcherApp.images
    var image by remember { mutableStateOf<ImageBitmap?>(null) }
    val useImage = settings.wallpaper == LauncherSettings.WALLPAPER_IMAGE
    LaunchedEffect(useImage, settings.wallpaperVersion, settings.blur) {
        image = if (useImage) images.loadWallpaper(settings.blur) else null
    }
    Box(Modifier.fillMaxSize()) {
        val img = image
        if (useImage && img != null) {
            Image(img, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            val g = gradientFor(if (useImage) "g0" else settings.wallpaper)
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(g.colors)))
        }
        // A fixed shade over photos only, so that white text stays readable. The gradients are dark already.
        if (useImage && img != null) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
    }
}
