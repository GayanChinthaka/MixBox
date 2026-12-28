package com.pokerlanka.mixbox.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.media.tv.TvContract
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** One card in a Home row: a movie, show or video that an app offers, or a shortcut into an app. */
data class Program(
    /** Stays the same when the app publishes its row again, so that focus stays on the card. */
    val key: String,
    val title: String,
    val subtitle: String,
    /** https:// or content:// address of the picture, or null. */
    val poster: String?,
    /** Width divided by height. */
    val ratio: Float,
    val intentUri: String,
    /** How much was watched, 0..1, or 0 when the app does not say. */
    val progress: Float = 0f,
) {
    /**
     * The intent to start, or null when it is not usable. The text comes from another app, so it must not
     * reach MixBox's own activities or pass on access to files.
     */
    fun launchIntent(ownPackage: String): Intent? = runCatching {
        Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME).apply {
            selector = null
            val grants = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
            flags = flags and grants.inv()
        }
    }.getOrNull()?.takeIf { it.component?.packageName != ownPackage && it.`package` != ownPackage }
}

data class HomeRow(
    val key: String,
    val packageName: String,
    val title: String,
    val programs: List<Program>,
    /** Shown on Home until the user changes it. */
    val defaultOn: Boolean,
)

/** The rows in the user's order. Rows that are new to the user come last. */
fun LauncherSettings.ordered(rows: List<HomeRow>): List<HomeRow> {
    val place = rowOrder.withIndex().associate { (i, key) -> key to i }
    return rows.sortedBy { place[it.key] ?: Int.MAX_VALUE }
}

fun LauncherSettings.isShown(row: HomeRow): Boolean = rowShown[row.key] ?: row.defaultOn

/** Moves [key] past its neighbour in [rows]. Rows that are not available now keep their place. */
fun LauncherSettings.moveRow(rows: List<HomeRow>, key: String, delta: Int): LauncherSettings {
    val shown = ordered(rows).map { it.key }
    val neighbour = shown.getOrNull(shown.indexOf(key) + delta) ?: return this
    val all = (rowOrder + shown.filter { it !in rowOrder }).toMutableList()
    val a = all.indexOf(key)
    val b = all.indexOf(neighbour)
    all[a] = neighbour
    all[b] = key
    return copy(rowOrder = all)
}

/**
 * The rows that apps publish for the TV home screen ("Continue Watching", "Trending Movies"), read from
 * Android's TV provider, plus shortcuts for Dialog Play, which publishes none.
 */
class TvRowsRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _rows = MutableStateFlow<List<HomeRow>?>(null)
    val rows: StateFlow<List<HomeRow>?> = _rows
    private val _askForRows = MutableStateFlow(false)
    /** True while Android can show rows, but the user has not allowed MixBox to read them. */
    val askForRows: StateFlow<Boolean> = _askForRows
    private var job: Job? = null
    private var observing = false

    private val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) = refresh(debounce = true)
    }

    private fun canRead() = context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Apps replace a row by deleting it and adding it again, so changes wait until the row is complete. */
    @Synchronized
    fun refresh(debounce: Boolean = false) {
        job?.cancel()
        job = scope.launch {
            if (debounce) delay(800)
            // Checked each time, because the permission can also change in the TV's settings.
            _askForRows.value = Build.VERSION.SDK_INT >= 26 && !canRead()
            _rows.value = load()
        }
    }

    private fun load(): List<HomeRow> {
        val rows = ArrayList<HomeRow>()
        if (Build.VERSION.SDK_INT >= 26 && canRead()) {
            observe()
            runCatching { watchNext()?.let(rows::add) }
            runCatching { rows += channels() }
        }
        dialogPlay()?.let(rows::add)
        // The order until the user changes it: things to continue, then other rows with something in them, then the rest.
        return rows.sortedBy { row ->
            when {
                !row.defaultOn || row.programs.isEmpty() -> 2
                row.key == WATCH_NEXT || row.title.contains("continue", ignoreCase = true) -> 0
                else -> 1
            }
        }
    }

    @RequiresApi(26)
    private fun observe() {
        if (observing) return
        observing = runCatching {
            val cr = context.contentResolver
            for (uri in listOf(TvContract.Channels.CONTENT_URI, TvContract.PreviewPrograms.CONTENT_URI, TvContract.WatchNextPrograms.CONTENT_URI)) {
                cr.registerContentObserver(uri, true, observer)
            }
        }.isSuccess
    }

    private class Raw(val channel: Long, val weight: Long, val id: Long, val time: Long, val program: Program)

    @RequiresApi(26)
    private fun channels(): List<HomeRow> {
        val byChannel = programs(TvContract.PreviewPrograms.CONTENT_URI, TvContract.PreviewPrograms.COLUMN_CHANNEL_ID)
            .sortedWith(compareByDescending<Raw> { it.weight }.thenBy { it.id })
            .groupBy({ it.channel }, { it.program })
        val used = HashSet<String>()
        val rows = ArrayList<HomeRow>()
        // The provider does not accept a selection from ordinary apps, so the filter is here.
        context.contentResolver.query(TvContract.Channels.CONTENT_URI, null, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.text(TvContract.Channels.COLUMN_TYPE) != TvContract.Channels.TYPE_PREVIEW) continue
                val pkg = c.text(TvContract.Channels.COLUMN_PACKAGE_NAME) ?: continue
                if (pkg == context.packageName || pkg in ADS) continue
                // Android keeps the rows of an app after it is removed from the TV. Nothing can open their cards.
                val app = appLabel(pkg) ?: continue
                val name = c.text(TvContract.Channels.COLUMN_DISPLAY_NAME)?.trim().orEmpty()
                val id = c.long(TvContract.Channels._ID)
                val base = "$pkg|${c.text(TvContract.Channels.COLUMN_INTERNAL_PROVIDER_ID)?.ifEmpty { null } ?: name}"
                rows += HomeRow(
                    key = if (used.add(base)) base else "$base#$id",
                    packageName = pkg,
                    title = listOfNotNull(app, name.ifEmpty { null }).joinToString(": "),
                    programs = byChannel[id].orEmpty().distinctBy { it.key },
                    defaultOn = c.long(TvContract.Channels.COLUMN_BROWSABLE) == 1L,
                )
            }
        }
        return rows
    }

    @RequiresApi(26)
    private fun watchNext(): HomeRow? {
        val list = programs(TvContract.WatchNextPrograms.CONTENT_URI, null).sortedByDescending { it.time }.map { it.program }
        return if (list.isEmpty()) null else HomeRow(WATCH_NEXT, "", "Play next", list.distinctBy { it.key }, defaultOn = true)
    }

    @RequiresApi(26)
    private fun programs(uri: Uri, channelColumn: String?): List<Raw> {
        val out = ArrayList<Raw>()
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                // Not browsable: the user removed this card on another home screen.
                if (c.long(TvContract.PreviewPrograms.COLUMN_BROWSABLE, 1) == 0L) continue
                val intent = c.text(TvContract.PreviewPrograms.COLUMN_INTENT_URI) ?: continue
                val duration = c.long(TvContract.PreviewPrograms.COLUMN_DURATION_MILLIS)
                val position = c.long(TvContract.PreviewPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS)
                out += Raw(
                    channel = channelColumn?.let { c.long(it) } ?: 0,
                    weight = c.long(TvContract.PreviewPrograms.COLUMN_WEIGHT),
                    id = c.long(TvContract.PreviewPrograms._ID),
                    time = if (channelColumn == null) c.long(TvContract.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS) else 0,
                    program = Program(
                        key = intent,
                        title = c.text(TvContract.PreviewPrograms.COLUMN_TITLE)?.trim().orEmpty(),
                        subtitle = c.text(TvContract.PreviewPrograms.COLUMN_SHORT_DESCRIPTION)?.trim().orEmpty(),
                        poster = c.text(TvContract.PreviewPrograms.COLUMN_POSTER_ART_URI) ?: c.text(TvContract.PreviewPrograms.COLUMN_THUMBNAIL_URI),
                        ratio = when (c.long(TvContract.PreviewPrograms.COLUMN_POSTER_ART_ASPECT_RATIO).toInt()) {
                            TvContract.PreviewPrograms.ASPECT_RATIO_3_2 -> 3f / 2
                            TvContract.PreviewPrograms.ASPECT_RATIO_4_3 -> 4f / 3
                            TvContract.PreviewPrograms.ASPECT_RATIO_1_1 -> 1f
                            TvContract.PreviewPrograms.ASPECT_RATIO_2_3 -> 2f / 3
                            5 -> 1000f / 1441 // Movie poster, added in a later Android version.
                            else -> 16f / 9
                        },
                        intentUri = intent,
                        progress = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                    ),
                )
            }
        }
        return out
    }

    /** Dialog Play publishes no rows, but it can be opened directly at these places. */
    private fun dialogPlay(): HomeRow? {
        val places = listOf(
            Triple("com.dialog.app.tv.LAUNCH_FAVOURITE", "Live TV", "Favourite channels, on now and next"),
            Triple("com.dialog.app.tv.LAUNCH_CATCHUP", "Catch-up", "TV guide and earlier programmes"),
            // Named after Viu, but it opens Dialog Play's page with all movies and series.
            Triple("com.dialog.app.tv.LAUNCH_VIU", "On demand", "Movies and series"),
        )
        val programs = places.mapNotNull { (action, title, about) ->
            val intent = Intent(action).setPackage(DIALOG_PLAY)
            val found = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo ?: return@mapNotNull null
            intent.setClassName(found.packageName, found.name)
            Program(key = action, title = title, subtitle = about, poster = null, ratio = 16f / 9, intentUri = intent.toUri(Intent.URI_INTENT_SCHEME))
        }
        return if (programs.isEmpty()) null else HomeRow("$DIALOG_PLAY|shortcuts", DIALOG_PLAY, appLabel(DIALOG_PLAY) ?: "Dialog Play", programs, defaultOn = true)
    }

    private fun appLabel(pkg: String): String? = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().trim()
    }.getOrNull()?.ifEmpty { null }

    private fun Cursor.text(column: String): String? = getColumnIndex(column).let { if (it < 0 || isNull(it)) null else getString(it) }
    private fun Cursor.long(column: String, default: Long = 0): Long = getColumnIndex(column).let { if (it < 0 || isNull(it)) default else getLong(it) }

    companion object {
        const val PERMISSION = "android.permission.READ_TV_LISTINGS"
        private const val WATCH_NEXT = "watch_next"
        /** Google's row of advertised apps ("Android TV Core Services: Apps Spotlight"). */
        private val ADS = setOf("com.google.android.tvrecommendations")
        private const val DIALOG_PLAY = "com.dialog.app.atv"
    }
}
