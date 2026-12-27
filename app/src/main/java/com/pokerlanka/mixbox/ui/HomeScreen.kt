package com.pokerlanka.mixbox.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.launcherApp

enum class RowKind(val prefix: String) { FAV("fav:"), ALL("all:") }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    homeSignal: Int,
    lastFocus: String?,
    onLastFocus: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onPickBanner: (AppEntry) -> Unit,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val ctx = LocalContext.current
    val images = ctx.launcherApp.images
    val scope = rememberCoroutineScope()

    val visible = remember(apps, settings.hidden) { apps.filter { it.packageName !in settings.hidden } }
    val byPkg = remember(visible) { visible.associateBy { it.packageName } }
    val favs = remember(visible, settings.favorites) { settings.favorites.mapNotNull { byPkg[it] } }
    val all = remember(visible, settings.order, settings.labels) {
        val idx = settings.order.withIndex().associate { it.value to it.index }
        visible.sortedWith(compareBy<AppEntry>({ idx[it.packageName] ?: Int.MAX_VALUE }, { settings.labelFor(it).lowercase() }))
    }
    val size = CardSize.entries[settings.cardSize.coerceIn(0, 2)]

    val requesters = remember { HashMap<String, FocusRequester>() }
    fun req(key: String) = requesters.getOrPut(key) { FocusRequester() }
    val columnState = rememberLazyListState()
    val favState = rememberLazyListState()
    val allState = rememberLazyListState()

    var editing by remember { mutableStateOf<Pair<AppEntry, RowKind>?>(null) }
    var renaming by remember { mutableStateOf<AppEntry?>(null) }
    var pendingFocus by remember { mutableStateOf<String?>(null) }

    fun firstKey(): String? = favs.firstOrNull()?.let { RowKind.FAV.prefix + it.packageName }
        ?: all.firstOrNull()?.let { RowKind.ALL.prefix + it.packageName }

    suspend fun focusKey(key: String?): Boolean {
        if (key == null) return false
        val (list, state, row) = if (key.startsWith(RowKind.FAV.prefix)) Triple(favs, favState, 0) else Triple(all, allState, 1)
        val i = list.indexOfFirst { key.endsWith(":" + it.packageName) }
        if (i < 0) return false
        columnState.scrollToItem(row)
        if (state.firstVisibleItemIndex > i || state.layoutInfo.visibleItemsInfo.none { it.index == i }) state.scrollToItem((i - 1).coerceAtLeast(0))
        repeat(6) {
            withFrameNanos { }
            if (runCatching { req(key).requestFocus() }.isSuccess) {
                // The row's focusRestorer sends focus that enters the row to the card it had last.
                // A second request, now from inside the row, lands on the card we asked for.
                withFrameNanos { }
                runCatching { req(key).requestFocus() }
                // The two focus moves start two scroll animations. Set the final position directly.
                withFrameNanos { }
                columnState.scrollToItem(row)
                state.scrollToItem((i - 1).coerceAtLeast(0))
                return true
            }
        }
        return false
    }

    fun focusFirst() {
        scope.launch {
            columnState.scrollToItem(0)
            favState.scrollToItem(0)
            allState.scrollToItem(0)
            focusKey(firstKey())
        }
    }

    // First show: go back to the card that had focus before (for example after Settings), else the first card.
    // On the very first start, wait until the default favourites are added.
    LaunchedEffect(settings.seeded) {
        if (!settings.seeded) return@LaunchedEffect
        if (!focusKey(lastFocus)) focusKey(firstKey())
    }
    var handledSignal by rememberSaveable { mutableIntStateOf(homeSignal) }
    LaunchedEffect(homeSignal) {
        if (homeSignal != handledSignal) {
            handledSignal = homeSignal
            editing = null
            renaming = null
            focusFirst()
        }
    }
    LaunchedEffect(pendingFocus) {
        val key = pendingFocus ?: return@LaunchedEffect
        if (!focusKey(key)) focusFirst()
        pendingFocus = null
    }
    BackHandler(enabled = editing == null && renaming == null) { focusFirst() }

    Column(Modifier.fillMaxSize().padding(top = 27.dp)) {
        TopBar(onOpenLauncherSettings = onOpenSettings, modifier = Modifier.padding(horizontal = 48.dp))
        Spacer(Modifier.height(12.dp))
        LazyColumn(state = columnState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 27.dp)) {
            item(key = "fav") {
                AppRow(
                    title = "Favourites",
                    apps = favs,
                    kind = RowKind.FAV,
                    state = favState,
                    emptyHint = "Long-press OK on any app below to add it here",
                    settings = settings,
                    size = size,
                    req = ::req,
                    onLastFocus = onLastFocus,
                    onLaunch = { ctx.startSafely(it.launchIntent()) },
                    onEdit = { app, kind -> editing = app to kind },
                )
            }
            item(key = "all") {
                AppRow(
                    title = "All apps",
                    apps = all,
                    kind = RowKind.ALL,
                    state = allState,
                    emptyHint = "No apps",
                    settings = settings,
                    size = size,
                    req = ::req,
                    onLastFocus = onLastFocus,
                    onLaunch = { ctx.startSafely(it.launchIntent()) },
                    onEdit = { app, kind -> editing = app to kind },
                )
            }
        }
    }

    editing?.let { (app, kind) ->
        val pkg = app.packageName
        val rowList = if (kind == RowKind.FAV) favs else all
        val pos = rowList.indexOfFirst { it.packageName == pkg }
        EditMenu(
            title = settings.labelFor(app),
            isFavorite = pkg in settings.favorites,
            hasCustomBanner = settings.banners.containsKey(pkg),
            position = "${pos + 1} / ${rowList.size}",
            onDismiss = {
                editing = null
                pendingFocus = kind.prefix + pkg
            },
            onToggleFavorite = {
                val wasFav = pkg in settings.favorites
                update { s -> s.copy(favorites = if (wasFav) s.favorites - pkg else s.favorites + pkg) }
                editing = null
                pendingFocus = if (wasFav && kind == RowKind.FAV) null else kind.prefix + pkg
                if (wasFav && kind == RowKind.FAV) focusFirst()
            },
            onMove = { delta ->
                val keys = rowList.map { it.packageName }.toMutableList()
                val i = keys.indexOf(pkg)
                val j = i + delta
                if (i >= 0 && j in keys.indices) {
                    keys.add(j, keys.removeAt(i))
                    update { s ->
                        if (kind == RowKind.FAV) s.copy(favorites = keys + s.favorites.filter { it !in keys })
                        else s.copy(order = keys)
                    }
                }
            },
            onRename = {
                editing = null
                renaming = app
            },
            onPickBanner = {
                editing = null
                onLastFocus(kind.prefix + pkg)
                onPickBanner(app)
            },
            onRemoveBanner = {
                settings.banners[pkg]?.let(images::deleteBanner)
                update { s -> s.copy(banners = s.banners - pkg) }
                editing = null
                pendingFocus = kind.prefix + pkg
            },
            onHide = {
                update { s -> s.copy(hidden = s.hidden + pkg) }
                editing = null
                focusFirst()
            },
            onAppInfo = {
                editing = null
                ctx.startSafely(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$pkg".toUri()))
            },
            onUninstall = {
                editing = null
                @Suppress("DEPRECATION")
                ctx.startSafely(Intent(Intent.ACTION_UNINSTALL_PACKAGE, "package:$pkg".toUri()))
            },
        )
    }

    renaming?.let { app ->
        RenameDialog(
            original = app.label,
            current = settings.labelFor(app),
            onDismiss = {
                renaming = null
                pendingFocus = RowKind.ALL.prefix + app.packageName
            },
            onSave = { name ->
                val clean = name.trim()
                update { s ->
                    s.copy(labels = if (clean.isEmpty() || clean == app.label) s.labels - app.packageName else s.labels + (app.packageName to clean))
                }
                renaming = null
                pendingFocus = RowKind.ALL.prefix + app.packageName
            },
        )
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppRow(
    title: String,
    apps: List<AppEntry>,
    kind: RowKind,
    state: LazyListState,
    emptyHint: String,
    settings: LauncherSettings,
    size: CardSize,
    req: (String) -> FocusRequester,
    onLastFocus: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onEdit: (AppEntry, RowKind) -> Unit,
) {
    val images = LocalContext.current.launcherApp.images
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Pal.text,
            modifier = Modifier.padding(start = 48.dp),
        )
        if (apps.isEmpty()) {
            Box(Modifier.padding(start = 48.dp, top = 16.dp, bottom = 24.dp)) {
                Text(emptyHint, fontSize = 16.sp, color = Pal.textDim)
            }
        } else {
            LazyRow(
                state = state,
                modifier = Modifier.fillMaxWidth().focusRestorer(),
                contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 16.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                items(apps, key = { it.packageName }) { app ->
                    val key = kind.prefix + app.packageName
                    AppCard(
                        app = app,
                        label = settings.labelFor(app),
                        customBanner = settings.banners[app.packageName]?.let(images::bannerFile),
                        size = size,
                        showLabel = settings.showLabels,
                        onClick = { onLaunch(app) },
                        onLongClick = { onEdit(app, kind) },
                        onFocused = { onLastFocus(key) },
                        modifier = Modifier.focusRequester(req(key)),
                    )
                }
            }
        }
    }
}
