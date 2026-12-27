package com.pokerlanka.mixbox.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import kotlin.math.roundToInt

/**
 * The card behind every app, movie and show. When it gets focus it grows, and gets a thin neon line,
 * a glow that fades outwards and a drop shadow. [below] is drawn under the card, in the space the caller gives it.
 */
@Composable
fun FocusCard(
    width: Dp,
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onFocused: () -> Unit = {},
    /** How much the focused card grows, and the point that stays in place. */
    grow: Float = 0.27f,
    origin: TransformOrigin = TransformOrigin.Center,
    below: @Composable (focused: Boolean, amount: () -> Float) -> Unit = { _, _ -> },
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    val line = remember(accent) { lerp(accent, Color.White, 0.4f) }

    // 0 = resting, 1 = focused. One eased value drives the size, the glow, the shadow and the line together.
    val t by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "focus",
    )

    // The focused card is drawn over its neighbours, so that they do not cut off its glow.
    Column(Modifier.zIndex(if (focused) 1f else 0f).width(width)) {
        Box(
            Modifier
                .size(width, height)
                .graphicsLayer {
                    val scale = 1f + grow * t
                    transformOrigin = origin
                    scaleX = scale
                    scaleY = scale
                }
                .drawBehind { if (t > 0f) drawGlow(accent, t) },
        ) {
            Surface(
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = modifier
                    .matchParentSize()
                    .onFocusChanged {
                        focused = it.isFocused
                        if (it.isFocused) onFocused()
                    },
                shape = ClickableSurfaceDefaults.shape(CardShape),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 0.97f),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Pal.surface,
                    contentColor = Pal.text,
                    focusedContainerColor = Pal.surface,
                    focusedContentColor = Color.White,
                    pressedContainerColor = Pal.surface,
                    pressedContentColor = Color.White,
                ),
            ) {
                Box(Modifier.matchParentSize(), content = content)
                if (t > 0f) Box(Modifier.matchParentSize().border(1.5.dp, line.copy(alpha = t), CardShape))
            }
        }
        below(focused) { t }
    }
}

private val GlowMargin = 46.dp

private fun DrawScope.drawGlow(accent: Color, amount: Float) {
    val image = Glows.get(size.width.roundToInt(), size.height.roundToInt(), accent, this)
    val m = GlowMargin.toPx().roundToInt()
    drawImage(
        image,
        dstOffset = IntOffset(-m, -m),
        dstSize = IntSize(size.width.roundToInt() + 2 * m, size.height.roundToInt() + 2 * m),
        alpha = amount,
    )
}

/**
 * Glow and shadow pictures, one for each card size and colour. The blur is made once in software,
 * because Compose can blur only on Android 12 and later, and because one picture is cheap to draw on each frame.
 */
private object Glows {
    private data class Key(val w: Int, val h: Int, val color: Int)
    private const val MAX = 8
    /** Half size is enough: the picture has no sharp edges. */
    private const val SCALE = 0.5f
    private val made = object : LinkedHashMap<Key, ImageBitmap>(MAX, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>?) = size > MAX
    }

    fun get(w: Int, h: Int, color: Color, density: Density): ImageBitmap =
        made.getOrPut(Key(w, h, color.toArgb())) { make(w.toFloat(), h.toFloat(), color, density) }

    private fun make(w: Float, h: Float, color: Color, density: Density): ImageBitmap = with(density) {
        val m = GlowMargin.toPx()
        val bmp = Bitmap.createBitmap(((w + 2 * m) * SCALE).roundToInt(), ((h + 2 * m) * SCALE).roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(SCALE, SCALE)
        canvas.translate(m, m)
        fun layer(c: Color, blur: Dp, grow: Dp, down: Dp) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = c.toArgb()
                maskFilter = BlurMaskFilter(blur.toPx(), BlurMaskFilter.Blur.NORMAL)
            }
            val g = grow.toPx()
            val r = CardCorner.toPx() + g
            canvas.drawRoundRect(RectF(-g, -g + down.toPx(), w + g, h + g + down.toPx()), r, r, paint)
        }
        // Shadow first, lower than the card. Then a wide soft glow, and a bright one close to the edge.
        layer(Color.Black.copy(alpha = 0.95f), blur = 16.dp, grow = 3.dp, down = 12.dp)
        layer(color.copy(alpha = 0.5f), blur = 10.dp, grow = 0.dp, down = 0.dp)
        layer(color.copy(alpha = 0.85f), blur = 3.dp, grow = 0.dp, down = 0.dp)
        bmp.asImageBitmap()
    }
}
