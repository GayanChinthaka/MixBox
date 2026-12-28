package com.pokerlanka.mixbox.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.LocalContentColor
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

private val RowShape = RoundedCornerShape(12.dp)
private val LocalRowFocused = compositionLocalOf { false }

/** A focusable list row. Left and right call [onLeft] and [onRight] when given, instead of moving focus. */
@Composable
fun MenuRow(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLeft: (() -> Unit)? = null,
    onRight: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    Surface(
        onClick = onClick,
        interactionSource = source,
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionLeft -> onLeft?.let { it(); true } ?: false
                    Key.DirectionRight -> onRight?.let { it(); true } ?: false
                    else -> false
                }
            },
        shape = ClickableSurfaceDefaults.shape(RowShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = Pal.text,
            focusedContainerColor = Pal.text,
            focusedContentColor = Pal.bg,
            pressedContainerColor = Color.White,
            pressedContentColor = Pal.bg,
        ),
    ) {
        CompositionLocalProvider(LocalRowFocused provides focused) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/** [about] is a smaller second line. With [arrows], the selected row shows that left and right change the value. */
@Composable
fun RowScope.RowText(title: String, value: String? = null, arrows: Boolean = false, about: String? = null) {
    val dim = LocalContentColor.current.copy(alpha = 0.65f)
    Column(Modifier.weight(1f)) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        if (about != null) Text(about, fontSize = 13.sp, color = dim, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
    if (value != null) Text(if (arrows && LocalRowFocused.current) "‹  $value  ›" else value, fontSize = 16.sp, color = dim)
}

/** A row that OK turns on and off. */
@Composable
fun SwitchRow(title: String, on: Boolean, modifier: Modifier = Modifier, value: String? = null, about: String? = null, onLeft: (() -> Unit)? = null, onRight: (() -> Unit)? = null, onClick: () -> Unit) {
    MenuRow(modifier, onClick = onClick, onLeft = onLeft, onRight = onRight) {
        RowText(title, value, about = about)
        // On the light selected row, the light accent colours are hard to see.
        val track = if (!on) LocalContentColor.current.copy(alpha = 0.3f) else if (LocalRowFocused.current) Color(0xFF1B6FD0) else LocalAccent.current
        Box(Modifier.size(38.dp, 22.dp).background(track, CircleShape).padding(3.dp), contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(16.dp).background(Color.White, CircleShape))
        }
    }
}

/** The panel at the right side that all setting pages use. */
@Composable
fun SidePanel(title: String, hint: String? = null, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f))
        Column(Modifier.width(460.dp).fillMaxHeight().background(Pal.bg.copy(alpha = 0.94f)).padding(horizontal = 24.dp).padding(top = 32.dp)) {
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Pal.text, modifier = Modifier.padding(horizontal = 16.dp))
            if (hint != null) Text(hint, fontSize = 14.sp, color = Pal.textDim, modifier = Modifier.padding(horizontal = 16.dp).padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
