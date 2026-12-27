package com.pokerlanka.mixbox.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import kotlin.math.max

/** Decodes an image no larger than about [reqW]x[reqH], with EXIF rotation applied. */
fun decodeSampled(context: Context, uri: Uri, reqW: Int, reqH: Int, config: Bitmap.Config = Bitmap.Config.ARGB_8888): Bitmap? = runCatching {
    val cr = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= reqW && bounds.outHeight / (sample * 2) >= reqH) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = config }
    val bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
    val rotation = runCatching {
        cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
    }.getOrDefault(0f)
    if (rotation == 0f) bmp else {
        val m = Matrix().apply { postRotate(rotation) }
        Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also { if (it !== bmp) bmp.recycle() }
    }
}.getOrNull()

/** Scales and crops [src] to fill exactly [w]x[h]. */
fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
    val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
    val cropW = (w / scale).toInt().coerceAtMost(src.width)
    val cropH = (h / scale).toInt().coerceAtMost(src.height)
    val left = (src.width - cropW) / 2
    val top = (src.height - cropH) / 2
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(out).drawBitmap(src, Rect(left, top, left + cropW, top + cropH), Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
    return out
}

/**
 * Blurs [bmp] in place with three box-blur passes, which looks close to a Gaussian blur.
 * Pure Kotlin, so it works on Android 9 without RenderScript. Run it on a small bitmap.
 */
fun blurInPlace(bmp: Bitmap, radius: Int) {
    if (radius < 1) return
    val w = bmp.width
    val h = bmp.height
    val px = IntArray(w * h)
    val tmp = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    repeat(3) {
        boxPass(px, tmp, w, h, radius, horizontal = true)
        boxPass(tmp, px, w, h, radius, horizontal = false)
    }
    bmp.setPixels(px, 0, w, 0, 0, w, h)
}

private fun boxPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val len = if (horizontal) w else h
    val div = 2 * r + 1
    for (line in 0 until lines) {
        fun idx(i: Int): Int {
            val c = i.coerceIn(0, len - 1)
            return if (horizontal) line * w + c else c * w + line
        }
        var a = 0; var rr = 0; var g = 0; var b = 0
        for (i in -r..r) {
            val p = src[idx(i)]
            a += p ushr 24; rr += (p shr 16) and 0xFF; g += (p shr 8) and 0xFF; b += p and 0xFF
        }
        for (i in 0 until len) {
            dst[idx(i)] = ((a / div) shl 24) or ((rr / div) shl 16) or ((g / div) shl 8) or (b / div)
            val pOut = src[idx(i - r)]
            val pIn = src[idx(i + r + 1)]
            a += (pIn ushr 24) - (pOut ushr 24)
            rr += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
            g += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
            b += (pIn and 0xFF) - (pOut and 0xFF)
        }
    }
}
