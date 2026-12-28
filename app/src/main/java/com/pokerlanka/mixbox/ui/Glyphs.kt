package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.LocalContentColor
import kotlin.math.cos
import kotlin.math.sin

/** Small icons drawn in code, so the app needs no icon library. */
enum class Glyph { WIFI, VPN, GEAR, TUNE, INPUT, PLUS, MINUS, ARROW_LEFT, ARROW_RIGHT, INFO, TRASH, PLAY, BROOM }

@Composable
fun GlyphIcon(glyph: Glyph, size: Dp = 22.dp, tint: Color = LocalContentColor.current) {
    Canvas(Modifier.size(size)) { drawGlyph(glyph, tint) }
}

private fun DrawScope.drawGlyph(glyph: Glyph, tint: Color) {
    val s = size.minDimension
    val sw = s * 0.09f
    val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun p(x: Float, y: Float) = Offset(x * s, y * s)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        drawLine(tint, p(x1, y1), p(x2, y2), strokeWidth = sw, cap = StrokeCap.Round)

    when (glyph) {
        Glyph.WIFI -> {
            val cx = s / 2
            val cy = s * 0.84f
            for (i in 1..3) {
                val r = s * 0.22f * i
                drawArc(
                    color = tint,
                    startAngle = 225f, sweepAngle = 90f, useCenter = false,
                    topLeft = Offset(cx - r, cy - r), size = Size(2 * r, 2 * r), style = stroke,
                )
            }
            drawCircle(tint, radius = sw * 0.9f, center = Offset(cx, cy - sw * 0.3f))
        }
        Glyph.VPN -> {
            drawArc(tint, 180f, 180f, false, p(0.33f, 0.14f), Size(0.34f * s, 0.5f * s), style = stroke)
            line(0.33f, 0.39f, 0.33f, 0.46f)
            line(0.67f, 0.39f, 0.67f, 0.46f)
            drawRoundRect(tint, p(0.22f, 0.44f), Size(0.56f * s, 0.42f * s), CornerRadius(0.08f * s))
        }
        Glyph.GEAR -> {
            val c = Offset(s / 2, s / 2)
            for (k in 0 until 8) {
                val a = Math.toRadians(k * 45.0)
                val inner = Offset(c.x + cos(a).toFloat() * 0.3f * s, c.y + sin(a).toFloat() * 0.3f * s)
                val outer = Offset(c.x + cos(a).toFloat() * 0.45f * s, c.y + sin(a).toFloat() * 0.45f * s)
                drawLine(tint, inner, outer, strokeWidth = 0.13f * s, cap = StrokeCap.Butt)
            }
            drawCircle(tint, radius = 0.28f * s, center = c, style = Stroke(width = 0.12f * s))
        }
        Glyph.TUNE -> {
            listOf(0.26f to 0.66f, 0.5f to 0.34f, 0.74f to 0.56f).forEach { (y, knob) ->
                line(0.14f, y, 0.86f, y)
                drawCircle(tint, radius = 0.085f * s, center = p(knob, y))
            }
        }
        Glyph.PLUS -> {
            line(0.22f, 0.5f, 0.78f, 0.5f)
            line(0.5f, 0.22f, 0.5f, 0.78f)
        }
        Glyph.PLAY -> {
            drawRoundRect(tint, p(0.1f, 0.2f), Size(0.8f * s, 0.6f * s), CornerRadius(0.1f * s), style = stroke)
            line(0.43f, 0.38f, 0.43f, 0.62f)
            line(0.43f, 0.38f, 0.62f, 0.5f)
            line(0.43f, 0.62f, 0.62f, 0.5f)
        }
        Glyph.MINUS -> line(0.22f, 0.5f, 0.78f, 0.5f)
        Glyph.ARROW_LEFT -> {
            line(0.78f, 0.5f, 0.24f, 0.5f)
            line(0.24f, 0.5f, 0.46f, 0.28f)
            line(0.24f, 0.5f, 0.46f, 0.72f)
        }
        Glyph.ARROW_RIGHT -> {
            line(0.22f, 0.5f, 0.76f, 0.5f)
            line(0.76f, 0.5f, 0.54f, 0.28f)
            line(0.76f, 0.5f, 0.54f, 0.72f)
        }
        Glyph.INFO -> {
            drawCircle(tint, radius = 0.4f * s, center = Offset(s / 2, s / 2), style = stroke)
            line(0.5f, 0.46f, 0.5f, 0.7f)
            drawCircle(tint, radius = sw * 0.75f, center = p(0.5f, 0.31f))
        }
        Glyph.TRASH -> {
            line(0.2f, 0.26f, 0.8f, 0.26f)
            line(0.4f, 0.26f, 0.42f, 0.14f)
            line(0.42f, 0.14f, 0.58f, 0.14f)
            line(0.58f, 0.14f, 0.6f, 0.26f)
            drawRoundRect(tint, p(0.27f, 0.32f), Size(0.46f * s, 0.54f * s), CornerRadius(0.06f * s), style = stroke)
            line(0.43f, 0.44f, 0.43f, 0.74f)
            line(0.57f, 0.44f, 0.57f, 0.74f)
        }
        Glyph.BROOM -> {
            line(0.84f, 0.12f, 0.56f, 0.42f)
            // The head: a wide brush below the handle, with three bristles.
            line(0.4f, 0.36f, 0.64f, 0.58f)
            line(0.4f, 0.36f, 0.14f, 0.62f)
            line(0.64f, 0.58f, 0.42f, 0.86f)
            line(0.14f, 0.62f, 0.42f, 0.86f)
            line(0.44f, 0.54f, 0.3f, 0.7f)
        }
        Glyph.INPUT -> {
            drawRoundRect(tint, p(0.14f, 0.2f), Size(0.72f * s, 0.5f * s), CornerRadius(0.05f * s), style = stroke)
            line(0.36f, 0.84f, 0.64f, 0.84f)
            line(0.3f, 0.45f, 0.62f, 0.45f)
            line(0.52f, 0.35f, 0.62f, 0.45f)
            line(0.52f, 0.55f, 0.62f, 0.45f)
        }
    }
}
