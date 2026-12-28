package com.pokerlanka.mixbox.status

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Since Android 14 an app can close only itself. */
val canFreeMemory = Build.VERSION.SDK_INT < 34

/**
 * Closes [packages] where they only wait in the background, and returns how many bytes of memory came free.
 * Android itself keeps the apps that are doing something, for example playing music or running a VPN.
 */
suspend fun freeMemory(context: Context, packages: List<String>): Long = withContext(Dispatchers.IO) {
    val am = context.getSystemService(ActivityManager::class.java) ?: return@withContext 0
    fun available() = ActivityManager.MemoryInfo().also(am::getMemoryInfo).availMem
    val before = available()
    packages.forEach(am::killBackgroundProcesses)
    // Android gives the memory back a moment after the apps are closed.
    delay(1_500)
    (available() - before).coerceAtLeast(0)
}
