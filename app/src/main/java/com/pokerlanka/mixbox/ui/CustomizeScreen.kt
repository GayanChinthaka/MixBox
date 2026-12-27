package com.pokerlanka.mixbox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.HomeRow
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.data.isShown
import com.pokerlanka.mixbox.data.moveRow
import com.pokerlanka.mixbox.data.ordered

/** The panel at the right side that all setting pages use. */
@Composable
private fun SidePanel(title: String, hint: String, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f))
        Column(Modifier.width(620.dp).fillMaxHeight().background(Pal.bg.copy(alpha = 0.88f)).padding(horizontal = 40.dp, vertical = 27.dp)) {
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
            Text(hint, fontSize = 15.sp, color = Pal.textDim, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            content()
        }
    }
}

/** Turn the rows on Home on and off, and change their order. */
@Composable
fun CustomizeScreen(
    rows: List<HomeRow>,
    settings: LauncherSettings,
    askForRows: Boolean,
    onAllow: () -> Unit,
    onBack: () -> Unit,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    BackHandler(onBack = onBack)
    val list = settings.ordered(rows)
    val state = rememberLazyListState()
    val first = remember { FocusRequester() }
    var moved by remember { mutableStateOf<String?>(null) }
    var place by remember { mutableStateOf(0 to 0) }
    fun move(key: String, delta: Int) {
        moved = key
        place = state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
        update { it.moveRow(rows, key, delta) }
    }

    SidePanel("Customize Home", "OK shows or hides a row. Left moves it up, right moves it down.") {
        if (list.isEmpty() && !askForRows) Text("No app on this TV has rows for Home yet.", fontSize = 18.sp, color = Pal.textDim)
        LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            if (askForRows) {
                item(key = HomeKey.ALLOW) { MenuRow(Modifier.focusRequester(first), onClick = onAllow) { RowText("Show rows from your apps…", "Allow") } }
            }
            itemsIndexed(list, key = { _, row -> row.key }) { i, row ->
                val on = settings.isShown(row)
                MenuRow(
                    if (i == 0 && !askForRows) Modifier.focusRequester(first) else Modifier,
                    onClick = { update { it.copy(rowShown = it.rowShown + (row.key to !on)) } },
                    onLeft = { move(row.key, -1) },
                    onRight = { move(row.key, 1) },
                ) { RowText(row.title, if (!on) "Off" else if (row.programs.isEmpty()) "On · empty now" else "On") }
            }
        }
    }
    LaunchedEffect(list.isEmpty(), askForRows) { runCatching { first.requestFocus() } }
    val order = list.map { it.key }
    // By itself the list follows its first row when that row moves down, which hides the row that takes its place.
    DisposableEffect(order) {
        if (moved != null) state.requestScrollToItem(place.first, place.second)
        onDispose { }
    }
    // A row that moves out of view takes the list along.
    LaunchedEffect(order) {
        val key = moved ?: return@LaunchedEffect
        withFrameNanos { }
        val info = state.layoutInfo
        val seen = info.visibleItemsInfo.firstOrNull { it.key == key }
        val whole = seen != null && seen.offset >= info.viewportStartOffset && seen.offset + seen.size <= info.viewportEndOffset
        if (!whole) state.animateScrollToItem((list.indexOfFirst { it.key == key } - 2).coerceAtLeast(0))
    }
}

/** Opened with "+" at the end of the favourites. */
@Composable
fun AddAppsScreen(apps: List<AppEntry>, settings: LauncherSettings, onBack: () -> Unit, update: ((LauncherSettings) -> LauncherSettings) -> Unit) {
    BackHandler(onBack = onBack)
    val list = remember(apps, settings.hidden, settings.labels) {
        apps.filter { it.packageName !in settings.hidden }.sortedBy { settings.labelFor(it).lowercase() }
    }
    val first = remember { FocusRequester() }
    SidePanel("Favourite Apps", "OK adds an app to Home or removes it.") {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
            itemsIndexed(list, key = { _, app -> app.packageName }) { i, app ->
                val pkg = app.packageName
                val on = pkg in settings.favorites
                MenuRow(if (i == 0) Modifier.focusRequester(first) else Modifier, onClick = {
                    update { s -> s.copy(favorites = if (pkg in s.favorites) s.favorites - pkg else s.favorites + pkg) }
                }) { RowText(settings.labelFor(app), if (on) "On Home" else "Add") }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}
