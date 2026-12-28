package com.pokerlanka.mixbox.data

import org.json.JSONArray
import org.json.JSONObject

/** Everything the launcher remembers. Stored as one JSON string in DataStore. */
data class LauncherSettings(
    val favorites: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    /** "g0".."g4" for a built-in gradient, [WALLPAPER_IMAGE] or [WALLPAPER_ONLINE]. */
    val wallpaper: String = "g0",
    val wallpaperVersion: Long = 0,
    val blur: Int = 0,
    /** Accent colour taken from the picked wallpaper image (ARGB). 0 when there is none. */
    val wallpaperAccent: Int = 0,
    /** Online photos: hours between two photos, when the photo was changed, its accent colour and its owner. */
    val onlineHours: Int = 6,
    val onlineAt: Long = 0,
    val onlineAccent: Int = 0,
    val onlineCredit: String = "",
    /** The photos shown before, latest last. */
    val onlineSeen: List<String> = emptyList(),
    val showLabels: Boolean = false,
    /** Network speed in bits per second (Mbps) instead of bytes per second (KB/s, MB/s). */
    val speedInBits: Boolean = false,
    /** Keys of the Home rows below the favourites, top to bottom. */
    val rowOrder: List<String> = emptyList(),
    /** Home rows that the user turned on or off. Other rows use their default. */
    val rowShown: Map<String, Boolean> = emptyMap(),
    val seeded: Boolean = false,
) {
    fun toJson(): String = JSONObject().apply {
        put("favorites", JSONArray(favorites))
        put("hidden", JSONArray(hidden.toList()))
        put("wallpaper", wallpaper)
        put("wallpaperVersion", wallpaperVersion)
        put("blur", blur)
        put("wallpaperAccent", wallpaperAccent)
        put("onlineHours", onlineHours)
        put("onlineAt", onlineAt)
        put("onlineAccent", onlineAccent)
        put("onlineCredit", onlineCredit)
        put("onlineSeen", JSONArray(onlineSeen))
        put("showLabels", showLabels)
        put("speedInBits", speedInBits)
        put("rowOrder", JSONArray(rowOrder))
        put("rowShown", JSONObject(rowShown as Map<*, *>))
        put("seeded", seeded)
    }.toString()

    companion object {
        const val WALLPAPER_IMAGE = "image"
        const val WALLPAPER_ONLINE = "online"

        fun fromJson(text: String): LauncherSettings = runCatching {
            val o = JSONObject(text)
            val d = LauncherSettings()
            LauncherSettings(
                favorites = o.optJSONArray("favorites").strings(),
                hidden = o.optJSONArray("hidden").strings().toSet(),
                wallpaper = o.optString("wallpaper", d.wallpaper),
                wallpaperVersion = o.optLong("wallpaperVersion", 0),
                blur = o.optInt("blur", d.blur),
                wallpaperAccent = o.optInt("wallpaperAccent", 0),
                onlineHours = o.optInt("onlineHours", d.onlineHours),
                onlineAt = o.optLong("onlineAt", 0),
                onlineAccent = o.optInt("onlineAccent", 0),
                onlineCredit = o.optString("onlineCredit"),
                onlineSeen = o.optJSONArray("onlineSeen").strings(),
                showLabels = o.optBoolean("showLabels", false),
                speedInBits = o.optBoolean("speedInBits", false),
                rowOrder = o.optJSONArray("rowOrder").strings(),
                rowShown = o.optJSONObject("rowShown")?.let { m -> m.keys().asSequence().associateWith { m.getBoolean(it) } }.orEmpty(),
                seeded = o.optBoolean("seeded", false),
            )
        }.getOrDefault(LauncherSettings())

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).map { getString(it) }
    }
}
