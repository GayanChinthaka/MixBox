package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.image.CardArt
import com.pokerlanka.mixbox.launcherApp
import java.io.File

/** Space under an app card for its name. It is always there, so that nothing moves when the name appears. */
val AppNameSpace = 38.dp

/** An app. Its name shows under the card while it has focus, or always when [showLabel] is on. */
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

    FocusCard(
        width = CardSize.widthDp.dp,
        height = CardSize.heightDp.dp,
        onClick = onClick,
        onLongClick = onLongClick,
        onFocused = onFocused,
        modifier = modifier,
        below = { focused, amount -> CardName(label, focused, showLabel, amount) },
    ) {
        CardArtContent(art, label, iconSize = (CardSize.heightDp * 0.5f).dp)
    }
}

@Composable
internal fun CardName(label: String, focused: Boolean, always: Boolean, amount: () -> Float) {
    Box(Modifier.fillMaxWidth().height(AppNameSpace).padding(top = 11.dp), contentAlignment = Alignment.TopCenter) {
        if (focused || always) {
            Text(
                text = label,
                fontSize = if (focused) 14.sp else 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (focused) Color.White else Pal.textDim,
                fontWeight = FontWeight.Normal,
                // The focused name may be wider than the card.
                modifier = (if (focused) Modifier.wrapContentWidth(unbounded = true).widthIn(max = 190.dp) else Modifier)
                    .graphicsLayer { alpha = if (always) 1f else amount() },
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
            Box(Modifier.fillMaxSize().background(iconBrush(art))) {
                Image(art.icon, contentDescription = label, modifier = Modifier.align(Alignment.Center).size(iconSize))
            }
        }
        else -> Box(Modifier.fillMaxSize().background(Pal.surfaceHi))
    }
}

/** A quiet gradient in the colour of the app's icon. */
internal fun iconBrush(art: CardArt): Brush {
    val base = Color(art.color)
    return Brush.linearGradient(listOf(lerp(base, Color.White, 0.10f), lerp(base, Color.Black, 0.55f)))
}
