package com.pokerlanka.mixbox.image

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Saves the wallpaper photo, and makes the cached blurred copy of it. */
class ImageStore(private val context: Context) {
    val photoFile = File(context.filesDir, "online.jpg")

    // One at a time, so that two quick changes of the blur do not delete each other's files.
    private val dispatcher = Dispatchers.IO.limitedParallelism(1)

    init {
        // Up to 2.1.0 the user could pick a picture. Nothing shows it any more.
        File(context.filesDir, "wallpaper.jpg").delete()
    }

    /** Makes the picture in [file] the wallpaper photo. Returns the accent colour taken from it, or null if it could not be read or saved. */
    suspend fun savePhoto(file: File): Int? = withContext(dispatcher) {
        val src = decodeSampled(file, WP_W, WP_H) ?: return@withContext null
        val out = centerCrop(src, WP_W, WP_H)
        src.recycle()
        val accent = accentFrom(out)
        val saved = save(out, photoFile)
        out.recycle()
        accent.takeIf { saved }
    }

    /** A bright, saturated colour from the image, light enough to show on the dark UI. */
    private fun accentFrom(bmp: Bitmap): Int {
        val p = Palette.from(bmp).maximumColorCount(16).generate()
        val swatch = p.lightVibrantSwatch ?: p.vibrantSwatch ?: p.lightMutedSwatch ?: p.dominantSwatch
        val hsl = swatch?.hsl?.copyOf() ?: return 0xFF63B3ED.toInt()
        hsl[1] = hsl[1].coerceAtLeast(0.45f)
        hsl[2] = hsl[2].coerceIn(0.62f, 0.78f)
        return ColorUtils.HSLToColor(hsl)
    }

    fun deletePhoto() {
        photoFile.delete()
        deleteBlurred()
    }

    private fun deleteBlurred() {
        context.cacheDir.listFiles { f -> f.name.startsWith("wp_blur_") }?.forEach { it.delete() }
    }

    /** The photo, blurred if [blur] > 0. The blurred copy is made once and cached on disk. */
    suspend fun loadPhoto(blur: Int): ImageBitmap? = withContext(dispatcher) {
        if (!photoFile.exists()) return@withContext null
        val file = if (blur <= 0) photoFile else {
            val cached = File(context.cacheDir, "wp_blur_${blur}_${photoFile.lastModified()}.jpg")
            if (!cached.exists()) {
                deleteBlurred()
                val small = decodeSampled(photoFile, BLUR_W, BLUR_H) ?: return@withContext null
                val work = centerCrop(small, BLUR_W, BLUR_H)
                small.recycle()
                blurInPlace(work, blur)
                val saved = save(work, cached)
                // With no space left for the cached copy, show the blurred picture directly.
                if (!saved) return@withContext work.asImageBitmap()
                work.recycle()
            }
            cached
        }
        // ARGB_8888: RGB_565 would save 1.8 MB but shows visible bands in smooth gradients.
        decodeSampled(file, WP_W, WP_H)?.asImageBitmap()
    }

    /** The middle of the photo with each of [blurs], at the size at which the blur is made, so that the difference shows. */
    suspend fun blurSamples(blurs: List<Int>): List<ImageBitmap> = withContext(dispatcher) {
        val small = decodeSampled(photoFile, BLUR_W, BLUR_H) ?: return@withContext emptyList()
        val whole = centerCrop(small, BLUR_W, BLUR_H)
        small.recycle()
        val samples = blurs.map { blur ->
            val part = Bitmap.createBitmap(whole, (BLUR_W - SAMPLE_W) / 2, (BLUR_H - SAMPLE_H) / 2, SAMPLE_W, SAMPLE_H).copy(Bitmap.Config.ARGB_8888, true)
            blurInPlace(part, blur)
            part.asImageBitmap()
        }
        whole.recycle()
        samples
    }

    /** False when it cannot be written, for example because the TV's storage is full. */
    private fun save(bmp: Bitmap, file: File): Boolean = runCatching {
        val tmp = File(file.parentFile, file.name + ".tmp")
        val written = tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        (written && tmp.renameTo(file)).also { if (!it) tmp.delete() }
    }.getOrDefault(false)

    companion object {
        const val WP_W = 1280
        const val WP_H = 720
        const val BLUR_W = 480
        const val BLUR_H = 270
        const val SAMPLE_W = 200
        const val SAMPLE_H = 100
    }
}
