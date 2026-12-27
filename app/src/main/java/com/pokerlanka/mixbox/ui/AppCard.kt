package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.image.CardArt
import com.pokerlanka.mixbox.launcherApp
import java.io.File

@Composable
fun AppCard(
    app: AppEntry,
    label: String,
    customBanner: File?,
    size: CardSize,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loader = LocalContext.current.launcherApp.art
    val key = loader.key(app, customBanner)
    val art by produceState(loader.peek(key), key) { value = loader.load(app, customBanner) }
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current

    Column(Modifier.width(size.widthDp.dp)) {
        Surface(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = modifier
                .size(size.widthDp.dp, size.heightDp.dp)
                .onFocusChanged {
                    focused = it.isFocused
                    if (it.isFocused) onFocused()
                },
            shape = ClickableSurfaceDefaults.shape(CardShape),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            border = ClickableSurfaceDefaults.border(
                focusedBorder = Border(BorderStroke(3.dp, accent), shape = CardShape),
            ),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Pal.surface,
                focusedContainerColor = Pal.surface,
                pressedContainerColor = Pal.surface,
            ),
        ) {
            CardArtContent(art, label, innerLabel = !showLabel)
        }
        if (showLabel) {
            Text(
                text = label,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (focused) Pal.text else Pal.textDim,
                fontWeight = if (focused) FontWeight.Medium else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, start = 2.dp),
            )
        }
    }
}

@Composable
private fun CardArtContent(art: CardArt?, label: String, innerLabel: Boolean) {
    when {
        art?.banner != null -> Image(
            art.banner, contentDescription = label,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
        )
        art?.icon != null -> {
            val base = Color(art.color)
            val brush = Brush.linearGradient(listOf(lerp(base, Color.White, 0.10f), lerp(base, Color.Black, 0.55f)))
            Box(Modifier.fillMaxSize().background(brush)) {
                Image(
                    art.icon, contentDescription = label,
                    modifier = Modifier.align(if (innerLabel) Alignment.Center else Alignment.Center).padding(bottom = if (innerLabel) 18.dp else 0.dp).size(56.dp),
                )
                if (innerLabel) {
                    Text(
                        label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = Color.White, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            }
        }
        else -> Box(Modifier.fillMaxSize().background(Pal.surfaceHi))
    }
}
