package com.pokerlanka.mixbox.home

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.pokerlanka.mixbox.MainActivity
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

/**
 * Makes the Home button open MixBox.
 *
 * The stock launcher asks for Home with a higher priority than an installed app may have. So Android always
 * chooses it, also after `cmd package set-home-activity`. An accessibility service gets the Home button first.
 * It sees only the Home button and the moment that the stock launcher opens (see res/xml/home_button_service.xml).
 *
 * Android waits half a second for an answer to a key, and then opens the stock launcher. The UI can be busy for
 * longer than that, so this service runs in its own process. The UI must not share variables with it.
 */
class HomeButtonService : AccessibilityService() {
    override fun onServiceConnected() {
        // When the TV starts, the stock launcher is on screen before this service runs.
        if (SystemClock.elapsedRealtime() < JUST_STARTED) openMixBox()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_HOME) return false
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            closeScreensaver()
            openMixBox()
        }
        return true
    }

    /** Something other than the Home button opened the stock launcher, for example an app that closed. */
    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && event.className == STOCK_HOME) openMixBox()
    }

    override fun onInterrupt() = Unit

    /** The UI asks to turn the service off. Only the service can do that. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == TURN_OFF) disableSelf()
        stopSelf()
        return START_NOT_STICKY
    }

    /** A screensaver would stay on top of MixBox. Waking the screen ends it, and does nothing when there is none. */
    @Suppress("DEPRECATION")
    private fun closeScreensaver() {
        getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "MixBox:home")
            ?.acquire(100)
    }

    private fun openMixBox() {
        startActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .setClass(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    companion object {
        private const val STOCK_HOME = "com.google.android.tvlauncher.MainActivity"
        private const val JUST_STARTED = 2 * 60_000L
        private const val TURN_OFF = "com.pokerlanka.mixbox.TURN_OFF_HOME_BUTTON"

        /** True while the user has this service turned on in the TV's accessibility settings. */
        fun isOn(context: Context): Boolean {
            val me = ComponentName(context, HomeButtonService::class.java)
            return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
                .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /** [isOn] now and after each change. */
        fun watch(context: Context): Flow<Boolean> = callbackFlow {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    trySend(isOn(context))
                }
            }
            val uri = Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            context.contentResolver.registerContentObserver(uri, false, observer)
            trySend(isOn(context))
            awaitClose { context.contentResolver.unregisterContentObserver(observer) }
        }.conflate()

        fun turnOff(context: Context) {
            context.startService(Intent(context, HomeButtonService::class.java).setAction(TURN_OFF))
        }
    }
}
