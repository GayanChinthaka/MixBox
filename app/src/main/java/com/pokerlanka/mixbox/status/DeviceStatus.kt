package com.pokerlanka.mixbox.status

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build

enum class NetKind { NONE, WIFI, ETHERNET, OTHER }

data class DeviceStatus(
    val net: NetKind = NetKind.NONE,
    val wifiLevel: Int = 0,
    val vpn: Boolean = false,
    val btOn: Boolean = false,
    val btAudio: Boolean = false,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
)

@SuppressLint("MissingPermission")
@Suppress("DEPRECATION")
fun readDeviceStatus(context: Context): DeviceStatus {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
    val vpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true ||
        cm?.allNetworks?.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true } == true
    val allCaps = cm?.allNetworks?.mapNotNull { cm.getNetworkCapabilities(it) }.orEmpty()
    val net = when {
        caps == null -> NetKind.NONE
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) || allCaps.any { it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) } -> NetKind.ETHERNET
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || allCaps.any { it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) } -> NetKind.WIFI
        else -> NetKind.OTHER
    }
    val wifiLevel = if (net == NetKind.WIFI) runCatching {
        val wm = context.applicationContext.getSystemService(WifiManager::class.java)
        WifiManager.calculateSignalLevel(wm.connectionInfo.rssi, 4)
    }.getOrDefault(3) else 0

    var btOn = false
    var btAudio = false
    val btAllowed = Build.VERSION.SDK_INT < 31 ||
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    if (btAllowed) runCatching {
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter != null && adapter.isEnabled) {
            btOn = true
            // The remote control is a Bluetooth device too, so only audio devices count as "connected".
            btAudio = adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED ||
                adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED
        }
    }

    val mi = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(mi)
    val gb = 1024f * 1024f * 1024f
    return DeviceStatus(
        net = net,
        wifiLevel = wifiLevel,
        vpn = vpn,
        btOn = btOn,
        btAudio = btAudio,
        ramUsedGb = (mi.totalMem - mi.availMem) / gb,
        ramTotalGb = mi.totalMem / gb,
    )
}
