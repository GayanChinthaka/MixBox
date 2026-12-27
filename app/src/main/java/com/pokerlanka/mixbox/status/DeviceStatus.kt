package com.pokerlanka.mixbox.status

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.SystemClock

data class DeviceStatus(
    val vpn: Boolean = false,
    /** Bytes per second received and sent by the whole TV, or -1 when unknown. */
    val downBps: Long = -1,
    val upBps: Long = -1,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
)

/** Counts the TV's total network traffic between two calls. */
class NetSpeedMeter {
    private var lastRx = -1L
    private var lastTx = -1L
    private var lastTime = 0L

    /** Returns (down, up) in bytes per second since the last call, or (-1, -1) for the first call. */
    fun sample(): Pair<Long, Long> {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val now = SystemClock.elapsedRealtime()
        if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) return -1L to -1L
        val result = if (lastTime == 0L || now <= lastTime) -1L to -1L else {
            val secs = (now - lastTime) / 1000.0
            ((rx - lastRx).coerceAtLeast(0) / secs).toLong() to ((tx - lastTx).coerceAtLeast(0) / secs).toLong()
        }
        lastRx = rx; lastTx = tx; lastTime = now
        return result
    }
}

@Suppress("DEPRECATION")
fun readDeviceStatus(context: Context, meter: NetSpeedMeter): DeviceStatus {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val vpn = cm?.allNetworks?.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true } == true
    val mi = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(mi)
    val gb = 1024f * 1024f * 1024f
    val (down, up) = meter.sample()
    return DeviceStatus(vpn = vpn, downBps = down, upBps = up, ramUsedGb = (mi.totalMem - mi.availMem) / gb, ramTotalGb = mi.totalMem / gb)
}
