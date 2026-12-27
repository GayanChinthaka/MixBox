package com.pokerlanka.mixbox.ui

import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.provider.Settings
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.pokerlanka.mixbox.status.DeviceStatus
import com.pokerlanka.mixbox.status.NetKind
import com.pokerlanka.mixbox.status.readDeviceStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TopBar(showWifiName: Boolean, onOpenLauncherSettings: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var status by remember { mutableStateOf(DeviceStatus()) }
    var inputs by remember { mutableStateOf<List<TvInputInfo>>(emptyList()) }
    var showInputs by remember { mutableStateOf(false) }

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000 - now % 60_000 + 50)
            }
        }
    }
    LaunchedEffect(lifecycle, showWifiName) {
        inputs = withContext(Dispatchers.IO) {
            runCatching {
                ctx.getSystemService(TvInputManager::class.java)?.tvInputList.orEmpty()
                    .filter { it.isPassthroughInput }
            }.getOrDefault(emptyList())
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                status = withContext(Dispatchers.IO) { readDeviceStatus(ctx, showWifiName) }
                delay(3_000)
            }
        }
    }

    val is24 = DateFormat.is24HourFormat(ctx)
    val time = remember(now, is24) { SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now)) }
    val amPm = remember(now, is24) { if (is24) "" else SimpleDateFormat("a", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now)) }

    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(time, fontSize = 40.sp, fontWeight = FontWeight.Light, color = Pal.text)
                if (amPm.isNotEmpty()) Text(" $amPm", fontSize = 18.sp, color = Pal.textDim, modifier = Modifier.padding(bottom = 7.dp))
            }
            Text(date, fontSize = 16.sp, color = Pal.textDim)
        }
        Spacer(Modifier.weight(1f))
        StatusIcons(status)
        Spacer(Modifier.width(16.dp))
        RamPill(status)
        Spacer(Modifier.width(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (inputs.isNotEmpty()) TopButton(Glyph.INPUT) { showInputs = true }
            TopButton(Glyph.WIFI) {
                ctx.startSafely(Intent(Settings.ACTION_WIFI_SETTINGS), fallback = Intent(Settings.ACTION_SETTINGS))
            }
            TopButton(Glyph.GEAR) { ctx.startSafely(Intent(Settings.ACTION_SETTINGS)) }
            TopButton(Glyph.TUNE, onClick = onOpenLauncherSettings)
        }
    }

    if (showInputs) {
        Dialog(onDismissRequest = { showInputs = false }) {
            Column(
                Modifier.width(420.dp).background(Pal.surface, RoundedCornerShape(16.dp)).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Inputs", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
                inputs.forEach { info ->
                    MenuRow(onClick = {
                        showInputs = false
                        ctx.startSafely(Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(info.id)))
                    }) { RowText(info.loadLabel(ctx).toString()) }
                }
            }
        }
    }
}

@Composable
private fun StatusIcons(s: DeviceStatus) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (s.vpn) {
            Row(
                Modifier.background(LocalAccent.current.copy(alpha = 0.22f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlyphIcon(Glyph.VPN, size = 16.dp, tint = Pal.text)
                Text(" VPN", fontSize = 13.sp, color = Pal.text)
            }
        }
        if (s.btOn) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.BLUETOOTH, tint = if (s.btAudio) Pal.text else Pal.textDim.copy(alpha = 0.6f))
                s.btDeviceName?.let { StatusName(it) }
            }
        }
        when (s.net) {
            NetKind.WIFI -> Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.WIFI, level = s.wifiLevel, tint = Pal.text)
                s.wifiName?.let { StatusName(it) }
            }
            NetKind.ETHERNET -> GlyphIcon(Glyph.ETHERNET, tint = Pal.text)
            NetKind.OTHER -> GlyphIcon(Glyph.WIFI, level = 3, tint = Pal.text)
            NetKind.NONE -> GlyphIcon(Glyph.NO_NET, tint = Pal.textDim)
        }
    }
}

@Composable
private fun StatusName(name: String) {
    Text(
        name, fontSize = 15.sp, color = Pal.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 6.dp).widthIn(max = 180.dp),
    )
}

@Composable
private fun RamPill(s: DeviceStatus) {
    if (s.ramTotalGb <= 0f) return
    Box(Modifier.background(Pal.chip, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 5.dp)) {
        Text(
            String.format(Locale.US, "RAM %.1f / %.1f GB", s.ramUsedGb, s.ramTotalGb),
            fontSize = 14.sp, color = Pal.textDim,
        )
    }
}

@Composable
private fun TopButton(glyph: Glyph, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Surface(
        onClick = onClick,
        modifier = Modifier.size(46.dp),
        shape = ClickableSurfaceDefaults.shape(CircleShape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Pal.chip,
            contentColor = Pal.text,
            focusedContainerColor = accent,
            focusedContentColor = Color.Black,
            pressedContainerColor = accent,
            pressedContentColor = Color.Black,
        ),
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) { GlyphIcon(glyph, size = 22.dp) }
    }
}
