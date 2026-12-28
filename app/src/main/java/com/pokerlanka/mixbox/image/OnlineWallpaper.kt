package com.pokerlanka.mixbox.image

import android.content.Context
import android.net.Uri
import com.pokerlanka.mixbox.data.LauncherPrefs
import com.pokerlanka.mixbox.data.LauncherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * The "Online photos" wallpaper: photos of the day from Bing, which need no account or key.
 * It has no Android service and no alarm. It works only while MixBox is on screen, because nobody sees the
 * wallpaper at other times, and a movie then keeps all of the TV's memory and network.
 */
class OnlineWallpaper(private val context: Context, private val prefs: LauncherPrefs, private val images: ImageStore) {
    private class Photo(val id: String, val credit: String)

    /** Changes the photo each time it is due. Runs until it is cancelled. */
    suspend fun run() {
        var retry = FIRST_RETRY
        while (true) {
            val s = prefs.settings.first()
            if (isDue(s, System.currentTimeMillis())) {
                if (!change(s)) {
                    // Usually there is no network yet, because the TV has just started.
                    delay(retry)
                    retry = (retry * 2).coerceAtMost(LAST_RETRY)
                    continue
                }
                retry = FIRST_RETRY
            }
            delay(60_000)
        }
    }

    private fun isDue(s: LauncherSettings, now: Long): Boolean =
        // A time in the future means that the TV's clock was wrong when the photo was saved.
        s.onlineAt == 0L || now < s.onlineAt || now - s.onlineAt >= s.onlineHours * 3_600_000L || !images.onlineFile.exists()

    private suspend fun change(s: LauncherSettings): Boolean = withContext(Dispatchers.IO) {
        val photos = runCatching { list() }.getOrNull().orEmpty()
        // The newest photo that was not shown yet. When all were shown, the one shown longest ago.
        val next = photos.firstOrNull { it.id !in s.onlineSeen } ?: photos.minByOrNull { s.onlineSeen.lastIndexOf(it.id) } ?: return@withContext false
        val bytes = runCatching { download("$HOST${next.id}_1920x1080.jpg", MAX_BYTES) }.getOrNull() ?: return@withContext false
        val raw = File(context.cacheDir, "online_download")
        val accent = runCatching {
            raw.writeBytes(bytes)
            images.importImage(Uri.fromFile(raw), images.onlineFile)
        }.getOrNull()
        raw.delete()
        if (accent == null) return@withContext false
        prefs.update {
            it.copy(
                onlineAt = System.currentTimeMillis(), onlineAccent = accent, onlineCredit = next.credit,
                onlineSeen = (it.onlineSeen - next.id + next.id).takeLast(SEEN),
            )
        }
        true
    }

    /** The photos of about the last two weeks, newest first. The service gives at most 8 at a time. */
    private fun list(): List<Photo> = listOf(0, 8).flatMap { from ->
        val bytes = download("$HOST/HPImageArchive.aspx?format=js&idx=$from&n=8&mkt=en-US", 256 * 1024) ?: return@flatMap emptyList()
        val array = JSONObject(String(bytes)).getJSONArray("images")
        (0 until array.length()).map { array.getJSONObject(it) }.map { Photo(it.getString("urlbase"), it.optString("copyright")) }
    }.distinctBy { it.id }

    private companion object {
        const val HOST = "https://www.bing.com"
        const val MAX_BYTES = 8 * 1024 * 1024
        /** More than the service offers at one time, so that a photo does not come back while there are new ones. */
        const val SEEN = 30
        const val FIRST_RETRY = 5_000L
        const val LAST_RETRY = 10 * 60_000L
    }
}
