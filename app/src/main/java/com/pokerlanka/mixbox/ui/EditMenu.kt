package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.launcherApp
import java.io.File

private val MenuShape = RoundedCornerShape(14.dp)
private val ItemShape = RoundedCornerShape(9.dp)
private val Danger = Color(0xFFFF8A80)
private val DangerFocused = Color(0xFFE5534B)

private fun KeyEvent.isSelectKey() = key == Key.DirectionCenter || key == Key.Enter || key == Key.NumPadEnter

/**
 * The long-press menu of an app card.
 * On Home: Remove, Move left, Move right.
 * On Apps: Add to Home (only for apps that are not on Home yet), App info, Uninstall.
 */
@Composable
fun EditMenu(
    anchor: IntRect?,
    onHome: Boolean,
    isFavorite: Boolean,
    position: Int,
    count: Int,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMove: (Int) -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val first = remember { FocusRequester() }
    // The menu opens while OK is still held on the remote. The remote keeps sending OK until it is
    // let go, and that release would press the first entry. Ignore OK until it is pressed again.
    var armed by remember { mutableStateOf(false) }

    // Opens next to the card: below it, or above it when there is no room below.
    val gap = with(LocalDensity.current) { 10.dp.roundToPx() }
    val placement = remember(anchor, gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val a = anchor ?: return IntOffset((windowSize.width - popupContentSize.width) / 2, (windowSize.height - popupContentSize.height) / 2)
                val x = a.left.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
                val below = a.bottom + gap
                val y = if (below + popupContentSize.height <= windowSize.height) below else (a.top - gap - popupContentSize.height).coerceAtLeast(0)
                return IntOffset(x, y)
            }
        }
    }
    Popup(popupPositionProvider = placement, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier
                .onPreviewKeyEvent { e ->
                    if (armed || !e.isSelectKey()) return@onPreviewKeyEvent false
                    if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                        armed = true
                        false
                    } else {
                        true
                    }
                }
                .width(160.dp)
                .clip(MenuShape)
                .background(Pal.surface.copy(alpha = 0.78f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), MenuShape)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (onHome) {
                val canLeft = position > 1
                val canRight = position < count
                MenuItem(Glyph.MINUS, "Remove", Modifier.focusRequester(first), onClick = onToggleFavorite)
                MenuItem(Glyph.ARROW_LEFT, "Move left", enabled = canLeft, onClick = { onMove(-1) })
                MenuItem(Glyph.ARROW_RIGHT, "Move right", enabled = canRight, onClick = { onMove(1) })
            } else {
                if (!isFavorite) MenuItem(Glyph.PLUS, "Add to Home", Modifier.focusRequester(first), onClick = onToggleFavorite)
                MenuItem(Glyph.INFO, "App info", if (isFavorite) Modifier.focusRequester(first) else Modifier, onClick = onAppInfo)
                MenuItem(Glyph.TRASH, "Uninstall", danger = true, onClick = onUninstall)
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

@Composable
private fun MenuItem(
    glyph: Glyph,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = LocalAccent.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(36.dp),
        shape = ClickableSurfaceDefaults.shape(ItemShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = if (danger) Danger else Pal.text,
            focusedContainerColor = if (danger) DangerFocused else accent,
            focusedContentColor = if (danger) Color.White else Color.Black,
            pressedContainerColor = if (danger) DangerFocused else accent,
            pressedContentColor = if (danger) Color.White else Color.Black,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Pal.textDim.copy(alpha = 0.4f),
        ),
    ) {
        Row(Modifier.padding(horizontal = 10.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(glyph, size = 15.dp)
            Spacer(Modifier.width(10.dp))
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}
