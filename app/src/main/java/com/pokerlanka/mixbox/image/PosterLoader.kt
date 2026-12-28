package com.pokerlanka.mixbox.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Pictures for the cards in Home rows. It downloads the picture addresses that apps publish with their rows.
 * Small copies stay on disk, so each is downloaded once.
 */
class PosterLoader(private val context: Context) {
    private val dispatcher = Dispatchers.IO.limitedParallelism(3)
    private val dir = File(context.cacheDir, "posters")
    private val cache = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = (value.width * value.height * 4).coerceAtLeast(1)
    }

    init {
        CoroutineScope(dispatcher).launch { trimDisk() }
    }

    fun peek(address: String?): ImageBitmap? = address?.let(cache::get)

    /** Null when the picture cannot be loaded now, for example before Wi-Fi is connected. */
    suspend fun load(address: String): ImageBitmap? = withContext(dispatcher) {
        cache.get(address) ?: runCatching { fromDisk(address) ?: fetch(address) }.getOrNull()
            ?.asImageBitmap()?.also { cache.put(address, it) }
    }

    private fun file(address: String): File {
        val hash = MessageDigest.getInstance("SHA-1").digest(address.toByteArray())
        return File(dir, hash.joinToString("") { "%02x".format(it) })
    }

    private fun fromDisk(address: String): Bitmap? {
        val f = file(address)
        if (!f.exists()) return null
        f.setLastModified(System.currentTimeMillis())
        return BitmapFactory.decodeFile(f.path) ?: null.also { f.delete() }
    }

    private fun fetch(address: String): Bitmap? {
        val uri = Uri.parse(address)
        val bytes = when (uri.scheme) {
            "https" -> download(address, MAX_BYTES)
            "content", "android.resource" -> context.contentResolver.openInputStream(uri)?.use { it.readUpTo(MAX_BYTES) }
            else -> null
        } ?: return null

        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outHeight <= 0) return null
        var sample = 1
        while (opts.outHeight / (sample * 2) >= HEIGHT) sample *= 2
        val full = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val small = if (full.height <= HEIGHT) full else {
            full.scale((full.width * HEIGHT / full.height).coerceAtLeast(1), HEIGHT).also { if (it !== full) full.recycle() }
        }
        save(small, file(address))
        return small
    }

    private fun save(bmp: Bitmap, file: File) {
        runCatching {
            dir.mkdirs()
            val tmp = File.createTempFile("poster", ".tmp", dir)
            tmp.outputStream().use { bmp.compress(if (bmp.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 90, it) }
            tmp.renameTo(file)
        }
    }

    /** Deletes the pictures that were not used for the longest time when the folder is over its limit. */
    private fun trimDisk() {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        for (f in files) {
            total += f.length()
            if (total > MAX_DISK) f.delete()
        }
    }

    private companion object {
        /** Card height on a 1080p TV (240 px) plus the growth of the focused card. */
        const val HEIGHT = 270
        const val MAX_BYTES = 8 * 1024 * 1024
        const val MAX_DISK = 30L * 1024 * 1024
    }
}
