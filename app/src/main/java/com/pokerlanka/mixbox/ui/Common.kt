package com.pokerlanka.mixbox.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text

/**
 * Starts an activity. Apps open in their own task. Settings panels pass [newTask] = false: they then
 * open in MixBox's task, so that the side panel shows MixBox behind it instead of a black screen.
 */
fun Context.startSafely(intent: Intent, fallback: Intent? = null, newTask: Boolean = true) {
    try {
        startActivity(if (newTask) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else intent)
    } catch (_: ActivityNotFoundException) {
        if (fallback != null) startSafely(fallback, newTask = newTask) else Toast.makeText(this, "Cannot open this on this TV", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(this, "Cannot open this on this TV", Toast.LENGTH_SHORT).show()
    }
}

private val RowShape = RoundedCornerShape(10.dp)

/** A focusable list row. Left and right call [onLeft] and [onRight] when given, instead of moving focus. */
@Composable
fun MenuRow(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLeft: (() -> Unit)? = null,
    onRight: (() -> Unit)? = null,
    compact: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val accent = LocalAccent.current
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 44.dp else 52.dp)
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> onLeft?.let { it(); true } ?: false
                    Key.DirectionRight -> onRight?.let { it(); true } ?: false
                    else -> false
                }
            },
        shape = ClickableSurfaceDefaults.shape(RowShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.05f),
            contentColor = Pal.text,
            focusedContainerColor = Color.White.copy(alpha = 0.14f),
            focusedContentColor = Color.White,
            pressedContainerColor = Color.White.copy(alpha = 0.2f),
        ),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, accent), shape = RowShape)),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (compact) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun RowScope.RowText(title: String, value: String? = null, arrows: Boolean = false) {
    Text(title, fontSize = 18.sp, modifier = Modifier.weight(1f))
    if (value != null) {
        Box { Text(if (arrows) "‹  $value  ›" else value, fontSize = 18.sp, color = Pal.textDim) }
    }
}

/** The panel at the right side that all setting pages use. */
@Composable
fun SidePanel(title: String, hint: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f))
        Column(Modifier.width(620.dp).fillMaxHeight().background(Pal.bg.copy(alpha = 0.88f)).padding(horizontal = 40.dp, vertical = 27.dp)) {
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
            Text(hint, fontSize = 15.sp, color = Pal.textDim, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            content()
        }
    }
}
