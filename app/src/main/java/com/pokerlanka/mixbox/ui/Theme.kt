package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

object Pal {
    val bg = Color(0xFF0D1015)
    val surface = Color(0xFF1A1F27)
    val surfaceHi = Color(0xFF252C37)
    val text = Color(0xFFE9EDF2)
    val textDim = Color(0xFF9AA4B2)
    val chip = Color(0x1FFFFFFF)
}

val Accents = listOf(
    Color(0xFF4FD1C5), // teal
    Color(0xFFF6AD55), // amber
    Color(0xFFB794F4), // violet
    Color(0xFFF687B3), // rose
    Color(0xFF63B3ED), // sky
    Color(0xFF9AE6B4), // mint
)
val AccentNames = listOf("Teal", "Amber", "Violet", "Rose", "Sky", "Mint")

val LocalAccent = staticCompositionLocalOf { Accents[0] }

val CardShape = RoundedCornerShape(12.dp)

@Composable
fun MixBoxTheme(accent: Color, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            onPrimary = Color.Black,
            background = Pal.bg,
            onBackground = Pal.text,
            surface = Pal.surface,
            onSurface = Pal.text,
            surfaceVariant = Pal.surfaceHi,
            onSurfaceVariant = Pal.textDim,
            border = accent,
        ),
    ) {
        CompositionLocalProvider(LocalAccent provides accent, content = content)
    }
}

enum class CardSize(val widthDp: Int, val label: String) {
    SMALL(164, "Small"), MEDIUM(200, "Medium"), LARGE(240, "Large");

    val heightDp get() = widthDp * 9 / 16
}
