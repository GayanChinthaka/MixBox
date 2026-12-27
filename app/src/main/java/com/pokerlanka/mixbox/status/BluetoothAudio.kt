package com.pokerlanka.mixbox.status

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Keeps connections to the Bluetooth audio profiles, so that the top bar can show the name of
 * connected headphones or a speaker. The remote control is not an audio device, so it is not listed.
 */
class BluetoothAudio(private val context: Context) {
    @Volatile private var a2dp: BluetoothProfile? = null
    @Volatile private var headset: BluetoothProfile? = null
    private var started = false

    private fun allowed() = Build.VERSION.SDK_INT < 31 ||
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    @Synchronized
    private fun start() {
        if (started || !allowed()) return
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return
        val listener = object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                if (profile == BluetoothProfile.A2DP) a2dp = proxy else headset = proxy
            }
            override fun onServiceDisconnected(profile: Int) {
                if (profile == BluetoothProfile.A2DP) a2dp = null else headset = null
            }
        }
        runCatching {
            adapter.getProfileProxy(context, listener, BluetoothProfile.A2DP)
            adapter.getProfileProxy(context, listener, BluetoothProfile.HEADSET)
            started = true
        }
    }

    /** Name of the first connected audio device, or null. */
    @SuppressLint("MissingPermission")
    fun connectedName(): String? {
        start()
        if (!allowed()) return null
        return runCatching {
            (a2dp?.connectedDevices.orEmpty() + headset?.connectedDevices.orEmpty())
                .firstNotNullOfOrNull { it.name?.takeIf { n -> n.isNotBlank() } }
        }.getOrNull()
    }
}
