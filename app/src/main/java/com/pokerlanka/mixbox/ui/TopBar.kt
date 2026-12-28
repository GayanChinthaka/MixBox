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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.pokerlanka.mixbox.status.NetSpeedMeter
import com.pokerlanka.mixbox.status.readDeviceStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TopBar(speedInBits: Boolean, onFreeMemory: (() -> Unit)?, onOpenLauncherSettings: () -> Unit, tabs: @Composable () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var status by remember { mutableStateOf(DeviceStatus()) }
    val meter = remember { NetSpeedMeter() }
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
    LaunchedEffect(lifecycle) {
        inputs = withContext(Dispatchers.IO) {
            runCatching {
                ctx.getSystemService(TvInputManager::class.java)?.tvInputList.orEmpty()
                    .filter { it.isPassthroughInput }
            }.getOrDefault(emptyList())
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // The time since the last measurement can be hours, while a movie was on. Start a new one.
            meter.sample()
            delay(500)
            while (true) {
                status = withContext(Dispatchers.IO) { readDeviceStatus(ctx, meter) }
                delay(2_000)
            }
        }
    }

    val is24 = DateFormat.is24HourFormat(ctx)
    val time = remember(now, is24) { SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(now)) }
    val amPm = remember(now, is24) { if (is24) "" else SimpleDateFormat("a", Locale.getDefault()).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(now)) }

    Column(modifier.fillMaxWidth()) {
        // Row 1: information only, never focusable. Time and date on the left, network and memory on the right.
        Row(Modifier.fillMaxWidth().height(28.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(time, fontSize = 20.sp, fontWeight = FontWeight.Normal, color = Pal.text, maxLines = 1, softWrap = false)
            if (amPm.isNotEmpty()) Text(" $amPm", fontSize = 11.sp, color = Pal.textDim, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 5.dp))
            Text("   $date", fontSize = 12.sp, color = Pal.textDim, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.weight(1f))
            StatusIcons(status)
            Spacer(Modifier.width(12.dp))
            NetSpeed(status, speedInBits)
            Text("   ·   ", fontSize = 11.sp, color = Pal.textDim.copy(alpha = 0.6f))
            RamUsage(status)
        }
        Spacer(Modifier.height(6.dp))
        // Row 2: navigation. Home | Apps on the left, buttons on the right.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            tabs()
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (inputs.isNotEmpty()) TopButton(Glyph.INPUT) { showInputs = true }
                if (onFreeMemory != null) TopButton(Glyph.BROOM, onClick = onFreeMemory)
                TopButton(Glyph.WIFI) {
                    ctx.startSafely(Intent(Settings.ACTION_WIFI_SETTINGS), fallback = Intent(Settings.ACTION_SETTINGS), newTask = false)
                }
                TopButton(Glyph.GEAR) { ctx.startSafely(Intent(Settings.ACTION_SETTINGS), newTask = false) }
                TopButton(Glyph.TUNE, onClick = onOpenLauncherSettings)
            }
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
                GlyphIcon(Glyph.VPN, size = 12.dp, tint = Pal.text)
                Text(" VPN", fontSize = 11.sp, color = Pal.text)
            }
        }
    }
}

/** Speed in bytes (KB/s, MB/s, base 1024) or in bits (Kbps, Mbps, base 1000). */
private fun speed(bytesPerSec: Long, bits: Boolean): String = if (bits) {
    val b = bytesPerSec * 8
    if (b < 1_000_000) "${b / 1000} Kbps" else String.format(Locale.US, "%.1f Mbps", b / 1_000_000.0)
} else {
    if (bytesPerSec < 1024 * 1024) "${bytesPerSec / 1024} KB/s" else String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
}

private val DownloadGreen = Color(0xFF4ADE80)
private val UploadBlue = Color(0xFF60A5FA)

@Composable
private fun NetSpeed(s: DeviceStatus, bits: Boolean) {
    if (s.downBps < 0) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("↓", fontSize = 12.sp, color = DownloadGreen, fontWeight = FontWeight.SemiBold)
        Text(" ${speed(s.downBps, bits)}", fontSize = 12.sp, color = Pal.text, maxLines = 1, softWrap = false)
        Spacer(Modifier.width(14.dp))
        Text("↑", fontSize = 12.sp, color = UploadBlue, fontWeight = FontWeight.SemiBold)
        Text(" ${speed(s.upBps, bits)}", fontSize = 12.sp, color = Pal.text, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun RamUsage(s: DeviceStatus) {
    if (s.ramTotalGb <= 0f) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("RAM ", fontSize = 12.sp, color = Pal.textDim, maxLines = 1, softWrap = false)
        Text(String.format(Locale.US, "%.2f", s.ramUsedGb), fontSize = 12.sp, color = Pal.text, maxLines = 1, softWrap = false)
        Text(String.format(Locale.US, " / %.2f GB", s.ramTotalGb), fontSize = 12.sp, color = Pal.textDim, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun TopButton(glyph: Glyph, onClick: () -> Unit) {
    val accent = LocalAccent.current
    Surface(
        onClick = onClick,
        modifier = Modifier.size(34.dp),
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
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { GlyphIcon(glyph, size = 17.dp) }
    }
}
