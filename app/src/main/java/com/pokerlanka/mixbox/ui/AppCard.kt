package com.pokerlanka.mixbox.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    // 0 = resting, 1 = focused. One eased value drives the size, the glow and the border together.
    val t by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "focus",
    )

    Column(Modifier.width(CardSize.widthDp.dp)) {
        Box(
            Modifier
                .size(CardSize.widthDp.dp, CardSize.heightDp.dp)
                .graphicsLayer {
                    val scale = 1f + 0.12f * t
                    scaleX = scale
                    scaleY = scale
                }
                .drawBehind {
                    if (t > 0f) {
                        // A soft halo in the accent colour, drawn just outside the card.
                        for ((spread, alpha) in listOf(10.dp to 0.10f, 5.dp to 0.22f)) {
                            val s = spread.toPx()
                            drawRoundRect(
                                color = accent.copy(alpha = alpha * t),
                                topLeft = Offset(-s, -s),
                                size = Size(size.width + 2 * s, size.height + 2 * s),
                                cornerRadius = CornerRadius(12.dp.toPx() + s),
                            )
                        }
                    }
                },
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
                    focusedContainerColor = Pal.surface,
                    pressedContainerColor = Pal.surface,
                ),
            ) {
                Box(Modifier.matchParentSize().border(2.dp, accent.copy(alpha = t), CardShape)) {
                    CardArtContent(art, label, iconSize = (CardSize.heightDp * 0.5f).dp)
                }
            }
        }
        if (showLabel) {
            Text(
                text = label,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (focused) Pal.text else Pal.textDim,
                fontWeight = if (focused) FontWeight.Medium else FontWeight.Normal,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, start = 2.dp),
            )
        }
    }
}

@Composable
internal fun CardArtContent(art: CardArt?, label: String, iconSize: Dp) {
    when {
        art?.banner != null -> Image(
            art.banner, contentDescription = label,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
        )
        art?.icon != null -> {
            val base = Color(art.color)
            val brush = Brush.linearGradient(listOf(lerp(base, Color.White, 0.10f), lerp(base, Color.Black, 0.55f)))
            Box(Modifier.fillMaxSize().background(brush)) {
                Image(art.icon, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(iconSize))
            }
        }
        else -> Box(Modifier.fillMaxSize().background(Pal.surfaceHi))
    }
}
