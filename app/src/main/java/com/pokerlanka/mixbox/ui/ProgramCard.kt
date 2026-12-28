package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.Program
import com.pokerlanka.mixbox.image.CardArt
import com.pokerlanka.mixbox.launcherApp
import kotlinx.coroutines.delay

val ProgramHeight = 114.dp
/** Height of cards that are only shortcuts, without pictures. */
val ShortcutHeight = 72.dp
/** Space under the cards of a row without focus, and of the row with focus, which shows the title and two lines about it. */
val RowGap = 18.dp
val ProgramTextSpace = 98.dp
private val ProgramTextWidth = 460.dp

val Program.shownRatio get() = ratio.coerceIn(0.5f, 2.4f)

/** A movie, show or video from an app's Home row. Its title shows under the card while it has focus. */
@Composable
fun ProgramCard(program: Program, app: AppEntry?, height: Dp, onClick: () -> Unit, onFocused: () -> Unit, modifier: Modifier = Modifier) {
    val posters = LocalContext.current.launcherApp.posters
    val image by produceState(posters.peek(program.poster), program.poster) {
        // The app can give the same program a new picture. Without this the old one stays.
        value = posters.peek(program.poster)
        val address = program.poster ?: return@produceState
        // The first tries can fail: after the TV starts, MixBox is on screen before Wi-Fi is connected.
        var wait = 3_000L
        repeat(7) {
            if (value == null) value = posters.load(address)
            if (value != null) return@produceState
            delay(wait)
            wait *= 2
        }
    }
    FocusCard(
        width = height * program.shownRatio,
        height = height,
        grow = 0.2f,
        // Grows to the right only, so that the left edge stays in line with the row title.
        origin = TransformOrigin(0f, 0.5f),
        onClick = onClick,
        onFocused = onFocused,
        modifier = modifier,
        below = { focused, amount -> 
            // The row makes room for the text by itself. The text must not change the height of the card's row.
            Box(Modifier.fillMaxWidth().layout { m, c -> val p = m.measure(c); layout(p.width, 0) { p.place(0, 0) } }) {
                if (focused) ProgramText(program, amount)
            }
         },
    ) {
        val img = image
        if (img != null) {
            Image(img, contentDescription = program.title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            TitleArt(program, app)
        }
        if (program.progress > 0f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.6f))) {
                Box(Modifier.fillMaxWidth(program.progress).height(4.dp).background(LocalAccent.current))
            }
        }
    }
}

/** For a program without a picture: its title on the app's colour. */
@Composable
private fun BoxScope.TitleArt(program: Program, app: AppEntry?) {
    val art = LocalContext.current.launcherApp.art
    val icon by produceState<CardArt?>(null, app) { value = app?.let { art.loadIcon(it) } }
    val shown = icon
    Column(Modifier.matchParentSize().then(if (shown != null) Modifier.background(quietBrush(shown)) else Modifier.background(Pal.surfaceHi)).padding(10.dp)) {
        shown?.icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(20.dp)) }
        Box(Modifier.weight(1f))
        Text(program.title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Darker than [iconBrush], so that shortcuts do not stand out more than the movies. */
private fun quietBrush(art: CardArt) = Brush.linearGradient(listOf(lerp(Color(art.color), Pal.surface, 0.45f), lerp(Color(art.color), Pal.surface, 0.85f)))

/** The text is wider than the card. It starts at the card's left edge, or further left when the screen ends. */
@Composable
private fun ProgramText(program: Program, amount: () -> Float) {
    val screen = LocalWindowInfo.current.containerSize.width
    Column(
        Modifier
            .layout { measurable, constraints ->
                val text = measurable.measure(Constraints(maxWidth = ProgramTextWidth.roundToPx()))
                layout(constraints.maxWidth, text.height) {
                    val left = coordinates?.positionInWindow()?.x?.toInt() ?: 0
                    val room = screen - SideSpace.roundToPx() - left
                    text.place((room - text.width).coerceAtMost(0), 0)
                }
            }
            .graphicsLayer { alpha = amount() }
            .padding(top = 21.dp),
    ) {
        Text(program.title, fontSize = 16.sp, fontWeight = FontWeight.Normal, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (program.subtitle.isNotEmpty()) {
            Text(program.subtitle, fontSize = 12.sp, lineHeight = 17.sp, color = Pal.textDim, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
