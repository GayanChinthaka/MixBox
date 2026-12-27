package com.pokerlanka.mixbox

import android.app.Application
import android.content.Context
import com.pokerlanka.mixbox.data.AppRepository
import com.pokerlanka.mixbox.data.LauncherPrefs
import com.pokerlanka.mixbox.image.CardArtLoader
import com.pokerlanka.mixbox.image.ImageStore
import com.pokerlanka.mixbox.status.BluetoothAudio

class LauncherApp : Application() {
    val prefs by lazy { LauncherPrefs(this) }
    val apps by lazy { AppRepository(this) }
    val art by lazy { CardArtLoader(this) }
    val images by lazy { ImageStore(this) }
    val bluetoothAudio by lazy { BluetoothAudio(this) }
}

val Context.launcherApp: LauncherApp get() = applicationContext as LauncherApp
