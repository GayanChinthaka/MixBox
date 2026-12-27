package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalTextStyle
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

val LocalAccent = staticCompositionLocalOf { Color(0xFF63B3ED) }

val CardCorner = 6.dp
val CardShape = RoundedCornerShape(CardCorner)

/** Space left and right of everything on Home and Apps. */
val SideSpace = 54.dp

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
        // The default text style spaces letters and lines too widely for small text on a TV.
        CompositionLocalProvider(LocalAccent provides accent, LocalTextStyle provides TextStyle(letterSpacing = 0.sp), content = content)
    }
}

/** One fixed card size: 96 x 54 dp (16:9). */
object CardSize {
    const val widthDp = 96
    const val heightDp = 54
}
