package com.pokerlanka.mixbox.data

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// A damaged file, for example after a power cut, must not stop the Home app from starting. It then starts with the defaults.
private val Context.store by preferencesDataStore(
    name = "launcher",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class LauncherPrefs(private val context: Context) {
    private val key = stringPreferencesKey("state")

    val settings: Flow<LauncherSettings> = context.store.data
        .map { p -> p[key]?.let(LauncherSettings::fromJson) ?: LauncherSettings() }
        .distinctUntilChanged()

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        context.store.edit { p ->
            val current = p[key]?.let(LauncherSettings::fromJson) ?: LauncherSettings()
            p[key] = transform(current).toJson()
        }
    }
}
