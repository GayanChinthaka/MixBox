package com.pokerlanka.mixbox.data

import org.json.JSONArray
import org.json.JSONObject

/** Everything the launcher remembers. Stored as one JSON string in DataStore. */
data class LauncherSettings(
    val favorites: List<String> = emptyList(),
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val labels: Map<String, String> = emptyMap(),
    /** Package name to file name in filesDir/banners. */
    val banners: Map<String, String> = emptyMap(),
    /** "g0".."g4" for a built-in gradient, or [WALLPAPER_IMAGE]. */
    val wallpaper: String = "g0",
    val wallpaperVersion: Long = 0,
    val dim: Int = 30,
    val blur: Int = 0,
    val cardSize: Int = 1,
    val showLabels: Boolean = true,
    val accent: Int = 0,
    val seeded: Boolean = false,
) {
    fun labelFor(app: AppEntry): String = labels[app.packageName] ?: app.label

    fun toJson(): String = JSONObject().apply {
        put("favorites", JSONArray(favorites))
        put("order", JSONArray(order))
        put("hidden", JSONArray(hidden.toList()))
        put("labels", JSONObject(labels as Map<*, *>))
        put("banners", JSONObject(banners as Map<*, *>))
        put("wallpaper", wallpaper)
        put("wallpaperVersion", wallpaperVersion)
        put("dim", dim)
        put("blur", blur)
        put("cardSize", cardSize)
        put("showLabels", showLabels)
        put("accent", accent)
        put("seeded", seeded)
    }.toString()

    companion object {
        const val WALLPAPER_IMAGE = "image"

        fun fromJson(text: String): LauncherSettings = runCatching {
            val o = JSONObject(text)
            val d = LauncherSettings()
            LauncherSettings(
                favorites = o.optJSONArray("favorites").strings(),
                order = o.optJSONArray("order").strings(),
                hidden = o.optJSONArray("hidden").strings().toSet(),
                labels = o.optJSONObject("labels").stringMap(),
                banners = o.optJSONObject("banners").stringMap(),
                wallpaper = o.optString("wallpaper", d.wallpaper),
                wallpaperVersion = o.optLong("wallpaperVersion", 0),
                dim = o.optInt("dim", d.dim),
                blur = o.optInt("blur", d.blur),
                cardSize = o.optInt("cardSize", d.cardSize).coerceIn(0, 2),
                showLabels = o.optBoolean("showLabels", d.showLabels),
                accent = o.optInt("accent", d.accent),
                seeded = o.optBoolean("seeded", false),
            )
        }.getOrDefault(LauncherSettings())

        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).map { getString(it) }

        private fun JSONObject?.stringMap(): Map<String, String> =
            if (this == null) emptyMap() else keys().asSequence().associateWith { getString(it) }
    }
}
