package com.pokerlanka.mixbox.status

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

data class DeviceStatus(
    val vpn: Boolean = false,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
)

@Suppress("DEPRECATION")
fun readDeviceStatus(context: Context): DeviceStatus {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val vpn = cm?.allNetworks?.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true } == true
    val mi = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(mi)
    val gb = 1024f * 1024f * 1024f
    return DeviceStatus(vpn = vpn, ramUsedGb = (mi.totalMem - mi.availMem) / gb, ramTotalGb = mi.totalMem / gb)
}
