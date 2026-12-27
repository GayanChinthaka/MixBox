package com.pokerlanka.mixbox.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Copies picked images into the app's own storage, and makes the cached blurred wallpaper. */
class ImageStore(private val context: Context) {
    private val wallpaperFile get() = File(context.filesDir, "wallpaper.jpg")
    private val bannerDir get() = File(context.filesDir, "banners").apply { mkdirs() }

    fun bannerFile(name: String) = File(bannerDir, name)

    suspend fun importWallpaper(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val src = decodeSampled(context, uri, WP_W, WP_H) ?: return@withContext false
        val out = centerCrop(src, WP_W, WP_H)
        src.recycle()
        save(out, wallpaperFile)
        out.recycle()
        context.cacheDir.listFiles { f -> f.name.startsWith("wp_blur_") }?.forEach { it.delete() }
        true
    }

    /** Returns the stored file name, or null if the image could not be read. */
    suspend fun importBanner(pkg: String, uri: Uri): String? = withContext(Dispatchers.IO) {
        val src = decodeSampled(context, uri, CardArtLoader.BANNER_W, CardArtLoader.BANNER_H) ?: return@withContext null
        val out = centerCrop(src, CardArtLoader.BANNER_W, CardArtLoader.BANNER_H)
        src.recycle()
        bannerDir.listFiles { f -> f.name.startsWith("${pkg}_") }?.forEach { it.delete() }
        val name = "${pkg}_${System.currentTimeMillis()}.jpg"
        save(out, File(bannerDir, name))
        out.recycle()
        name
    }

    fun deleteBanner(name: String) {
        File(bannerDir, name).delete()
    }

    fun hasWallpaperImage() = wallpaperFile.exists()

    fun deleteWallpaper() {
        wallpaperFile.delete()
        context.cacheDir.listFiles { f -> f.name.startsWith("wp_blur_") }?.forEach { it.delete() }
    }

    /** The wallpaper image, blurred if [blur] > 0. The blurred copy is made once and cached on disk. */
    suspend fun loadWallpaper(blur: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val wp = wallpaperFile
        if (!wp.exists()) return@withContext null
        val file = if (blur <= 0) wp else {
            val cached = File(context.cacheDir, "wp_blur_${blur}_${wp.lastModified()}.jpg")
            if (!cached.exists()) {
                context.cacheDir.listFiles { f -> f.name.startsWith("wp_blur_") }?.forEach { it.delete() }
                val small = decodeSampled(context, Uri.fromFile(wp), BLUR_W, BLUR_H) ?: return@withContext null
                val work = centerCrop(small, BLUR_W, BLUR_H)
                small.recycle()
                blurInPlace(work, blur)
                save(work, cached)
                work.recycle()
            }
            cached
        }
        // ARGB_8888: RGB_565 would save 1.8 MB but shows visible bands in smooth gradients.
        decodeSampled(context, Uri.fromFile(file), WP_W, WP_H)?.asImageBitmap()
    }

    private fun save(bmp: Bitmap, file: File) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        tmp.renameTo(file)
    }

    companion object {
        const val WP_W = 1280
        const val WP_H = 720
        const val BLUR_W = 480
        const val BLUR_H = 270
    }
}
