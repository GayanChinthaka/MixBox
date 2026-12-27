package com.pokerlanka.mixbox.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.pokerlanka.mixbox.data.AppEntry
import java.io.File

/** What a card shows: the app's TV banner, or an icon on a colour taken from the icon. */
class CardArt(val banner: ImageBitmap?, val icon: ImageBitmap?, val color: Int, val bytes: Int)

class CardArtLoader(private val context: Context) {
    private val pm = context.packageManager
    // Two at a time, so loading art does not starve the UI thread of CPU on the Mi Box 4.
    private val dispatcher = Dispatchers.IO.limitedParallelism(2)
    private val cache = object : LruCache<String, CardArt>(20 * 1024 * 1024) {
        override fun sizeOf(key: String, value: CardArt) = value.bytes.coerceAtLeast(1)
    }

    fun key(app: AppEntry, custom: File?): String =
        "${app.packageName}|${app.updated}|${custom?.path}|${custom?.lastModified()}"

    fun peek(key: String): CardArt? = cache.get(key)

    suspend fun load(app: AppEntry, custom: File?): CardArt = withContext(dispatcher) {
        val k = key(app, custom)
        cache.get(k) ?: build(app, custom).also { cache.put(k, it) }
    }

    /** The app's icon and colour, also when the app has a banner. */
    suspend fun loadIcon(app: AppEntry): CardArt = withContext(dispatcher) {
        val k = "icon|${key(app, null)}"
        cache.get(k) ?: iconArt(app).also { cache.put(k, it) }
    }

    private fun build(app: AppEntry, custom: File?): CardArt {
        if (custom != null && custom.exists()) {
            decodeSampled(context, Uri.fromFile(custom), BANNER_W, BANNER_H)?.let { return it.toBannerArt() }
        }
        val banner = runCatching { pm.getActivityBanner(app.component) ?: pm.getApplicationBanner(app.packageName) }.getOrNull()
        if (banner != null) {
            return runCatching { banner.toBitmap(BANNER_W, BANNER_H) }.getOrNull()?.toBannerArt() ?: iconArt(app)
        }
        return iconArt(app)
    }

    private fun iconArt(app: AppEntry): CardArt {
        val drawable = runCatching { pm.getActivityIcon(app.component) }.getOrNull() ?: pm.defaultActivityIcon
        val bmp = drawable.toBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        val palette = Palette.from(bmp).maximumColorCount(12).generate()
        val fallback = 0xFF37474F.toInt()
        val color = palette.getDarkVibrantColor(palette.getMutedColor(palette.getDominantColor(fallback)))
        return CardArt(null, bmp.asImageBitmap(), color, bmp.byteCount)
    }

    private fun Bitmap.toBannerArt() = CardArt(asImageBitmap(), null, 0, byteCount)

    companion object {
        const val BANNER_W = 384
        const val BANNER_H = 216
        const val ICON_PX = 128
    }
}
