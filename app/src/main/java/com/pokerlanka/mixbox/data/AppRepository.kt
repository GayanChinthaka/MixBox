package com.pokerlanka.mixbox.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AppEntry(
    val packageName: String,
    val label: String,
    val component: ComponentName,
    val leanback: Boolean,
    val updated: Long,
) {
    fun launchIntent(): Intent = Intent(Intent.ACTION_MAIN)
        .addCategory(if (leanback) Intent.CATEGORY_LEANBACK_LAUNCHER else Intent.CATEGORY_LAUNCHER)
        .setComponent(component)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
}

/** The list of launchable apps. Updates itself when an app is installed, updated or removed. */
class AppRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _apps = MutableStateFlow<List<AppEntry>?>(null)
    val apps: StateFlow<List<AppEntry>?> = _apps
    private var job: Job? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) = refresh(debounce = true)
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        refresh()
    }

    fun refresh(debounce: Boolean = false) {
        job?.cancel()
        job = scope.launch {
            // The first list must not wait: onResume asks again right after the start.
            if (debounce && _apps.value != null) delay(400)
            _apps.value = load()
        }
    }

    private fun load(): List<AppEntry> {
        val pm = context.packageManager
        val own = context.packageName
        val result = LinkedHashMap<String, AppEntry>()
        fun add(category: String, leanback: Boolean) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val ai = ri.activityInfo ?: continue
                if (ai.packageName == own || result.containsKey(ai.packageName)) continue
                val updated = runCatching { pm.getPackageInfo(ai.packageName, 0).lastUpdateTime }.getOrDefault(0L)
                result[ai.packageName] = AppEntry(
                    packageName = ai.packageName,
                    label = ri.loadLabel(pm).toString().trim().ifEmpty { ai.packageName },
                    component = ComponentName(ai.packageName, ai.name),
                    leanback = leanback,
                    updated = updated,
                )
            }
        }
        // TV activities first, so an app with both keeps its TV entry.
        add(Intent.CATEGORY_LEANBACK_LAUNCHER, leanback = true)
        add(Intent.CATEGORY_LAUNCHER, leanback = false)
        return result.values.sortedBy { it.label.lowercase() }
    }
}
