package com.pokerlanka.mixbox.data

import org.json.JSONArray
import org.json.JSONObject

/** Everything the launcher remembers. Stored as one JSON string in DataStore. */
data class LauncherSettings(
    val favorites: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val labels: Map<String, String> = emptyMap(),
    /** Package name to file name in filesDir/banners. */
    val banners: Map<String, String> = emptyMap(),
    /** "g0".."g4" for a built-in gradient, or [WALLPAPER_IMAGE]. */
    val wallpaper: String = "g0",
    val wallpaperVersion: Long = 0,
    val blur: Int = 0,
    /** Accent colour taken from the picked wallpaper image (ARGB). 0 when there is none. */
    val wallpaperAccent: Int = 0,
    val showLabels: Boolean = false,
    /** Network speed in bits per second (Mbps) instead of bytes per second (KB/s, MB/s). */
    val speedInBits: Boolean = false,
    /** Keys of the Home rows below the favourites, top to bottom. */
    val rowOrder: List<String> = emptyList(),
    /** Home rows that the user turned on or off. Other rows use their default. */
    val rowShown: Map<String, Boolean> = emptyMap(),
    val seeded: Boolean = false,
) {
    fun labelFor(app: AppEntry): String = labels[app.packageName] ?: app.label

    fun toJson(): String = JSONObject().apply {
        put("favorites", JSONArray(favorites))
        put("hidden", JSONArray(hidden.toList()))
        put("labels", JSONObject(labels as Map<*, *>))
        put("banners", JSONObject(banners as Map<*, *>))
        put("wallpaper", wallpaper)
        put("wallpaperVersion", wallpaperVersion)
        put("blur", blur)
        put("wallpaperAccent", wallpaperAccent)
        put("showLabels", showLabels)
        put("speedInBits", speedInBits)
        put("rowOrder", JSONArray(rowOrder))
        put("rowShown", JSONObject(rowShown as Map<*, *>))
        put("seeded", seeded)
    }.toString()

    companion object {
        const val WALLPAPER_IMAGE = "image"

        fun fromJson(text: String): LauncherSettings = runCatching {
            val o = JSONObject(text)
            val d = LauncherSettings()
            LauncherSettings(
                favorites = o.optJSONArray("favorites").strings(),
                hidden = o.optJSONArray("hidden").strings().toSet(),
                labels = o.optJSONObject("labels").stringMap(),
                banners = o.optJSONObject("banners").stringMap(),
                wallpaper = o.optString("wallpaper", d.wallpaper),
                wallpaperVersion = o.optLong("wallpaperVersion", 0),
                blur = o.optInt("blur", d.blur),
                wallpaperAccent = o.optInt("wallpaperAccent", 0),
                showLabels = o.optBoolean("showLabels", false),
                speedInBits = o.optBoolean("speedInBits", false),
                rowOrder = o.optJSONArray("rowOrder").strings(),
                rowShown = o.optJSONObject("rowShown")?.let { m -> m.keys().asSequence().associateWith { m.getBoolean(it) } }.orEmpty(),
                seeded = o.optBoolean("seeded", false),
            )
        }.getOrDefault(LauncherSettings())

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).map { getString(it) }

        private fun JSONObject?.stringMap(): Map<String, String> =
            if (this == null) emptyMap() else keys().asSequence().associateWith { getString(it) }
    }
}
