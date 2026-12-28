package com.pokerlanka.mixbox.ui

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.HomeRow
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.data.isShown
import com.pokerlanka.mixbox.data.ordered
import com.pokerlanka.mixbox.status.canFreeMemory
import com.pokerlanka.mixbox.status.freeMemory

enum class RowKind(val prefix: String) { FAV("fav:"), ALL("all:") }

/** The two pages behind the top bar tabs: Home shows the favourites and the apps' rows, Apps shows all apps. */
enum class Page { HOME, APPS }

@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    tvRows: List<HomeRow>,
    askForRows: Boolean,
    settings: LauncherSettings,
    homeSignal: Int,
    page: Page,
    onPage: (Page) -> Unit,
    lastFocus: String?,
    onLastFocus: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onAddApps: () -> Unit,
    onAllowRows: () -> Unit,
    onCustomize: () -> Unit,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentPage by rememberUpdatedState(page)

    // In alphabetical order, as AppRepository gives them.
    val all = remember(apps, settings.hidden) { apps.filter { it.packageName !in settings.hidden } }
    val byPkg = remember(all) { all.associateBy { it.packageName } }
    val favs = remember(all, settings.favorites) { settings.favorites.mapNotNull { byPkg[it] } }
    val rows = remember(tvRows, settings.rowOrder, settings.rowShown) {
        settings.ordered(tvRows).filter { it.programs.isNotEmpty() && settings.isShown(it) }
    }
    val currentRows by rememberUpdatedState(rows)
    val currentAsk by rememberUpdatedState(askForRows)
    val currentFavs by rememberUpdatedState(favs)
    val currentAll by rememberUpdatedState(all)

    val requesters = remember { HashMap<String, FocusRequester>() }
    // Where each card is on screen, so that its menu can open next to it.
    val cardBounds = remember { HashMap<String, IntRect>() }
    fun req(key: String) = requesters.getOrPut(key) { FocusRequester() }
    val navHome = remember { FocusRequester() }
    val navApps = remember { FocusRequester() }
    val homeState = rememberLazyListState()
    val rowStates = remember { HashMap<String, LazyListState>() }
    fun rowState(key: String) = rowStates.getOrPut(key) { LazyListState() }
    val gridState = rememberLazyGridState()

    // The card that had focus last in each row on Home: row key to item key.
    val lastCards = remember { HashMap<String, String>() }

    var editing by remember { mutableStateOf<Pair<AppEntry, RowKind>?>(null) }
    var pendingFocus by remember { mutableStateOf<String?>(null) }
    // Where the title of the focused row stays on screen, measured from the end of the top bar.
    val rowTop = with(LocalDensity.current) { (56.dp - TopArea).roundToPx() }
    var pinJob by remember { mutableStateOf<Job?>(null) }

    /** Scrolls Home so that row [index] is near the top. The first row shows the top bar again. */
    fun pinRow(index: Int) {
        pinJob?.cancel()
        pinJob = scope.launch {
            val target = if (index == 0) 0 else rowTop
            fun offset() = homeState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.offset
            if (offset() == null) homeState.scrollToItem(index, -target)
            val start = offset() ?: return@launch
            // Rows change height while focus moves, so each frame is aimed at where the row is now.
            homeState.scroll {
                animate(0f, 1f, animationSpec = tween(360, easing = FastOutSlowInEasing)) { p, _ ->
                    offset()?.let { scrollBy(it - (start + (target - start) * p)) }
                }
            }
        }
    }

    /** Requests focus twice: the list's focusRestorer sends focus that enters it to the card it had last. */
    suspend fun requestTwice(key: String): Boolean {
        repeat(8) {
            withFrameNanos { }
            if (runCatching { req(key).requestFocus() }.isSuccess) {
                withFrameNanos { }
                runCatching { req(key).requestFocus() }
                return true
            }
        }
        return false
    }

    /** The row on Home and the place in that row of a focus key, or null when it is not there. */
    fun findOnHome(key: String): Pair<Int, Int>? {
        val rowList = currentRows
        return when {
            key == HomeKey.ADD -> 0 to currentFavs.size
            key == HomeKey.ALLOW -> if (currentAsk) rowList.size + 1 to 0 else null
            key == HomeKey.CUSTOMIZE -> rowList.size + (if (currentAsk) 2 else 1) to 0
            key.startsWith(RowKind.FAV.prefix) -> currentFavs.indexOfFirst { RowKind.FAV.prefix + it.packageName == key }.takeIf { it >= 0 }?.let { 0 to it }
            else -> {
                for ((r, row) in rowList.withIndex()) {
                    val i = row.programs.indexOfFirst { HomeKey.program(row, it) == key }
                    if (i >= 0) return r + 1 to i
                }
                null
            }
        }
    }

    /** Moves focus to a card or button, switching to its page first if needed. */
    suspend fun focusKey(key: String?): Boolean {
        if (key == null) return false
        if (key.startsWith(RowKind.ALL.prefix)) {
            val i = currentAll.indexOfFirst { RowKind.ALL.prefix + it.packageName == key }
            if (i < 0) return false
            if (currentPage != Page.APPS) {
                onPage(Page.APPS)
                withFrameNanos { }
            }
            gridState.scrollToItem(i)
            return requestTwice(key)
        }
        val (r, i) = findOnHome(key) ?: return false
        if (currentPage != Page.HOME) {
            onPage(Page.HOME)
            withFrameNanos { }
        }
        val list = if (r == 0) rowState(FAVOURITES) else currentRows.getOrNull(r - 1)?.let { rowState(it.key) }
        pinJob?.cancel()
        if (r == 0) homeState.animateScrollToItem(0) else homeState.scrollToItem(r, -rowTop)
        withFrameNanos { }
        // Favourites scroll only as far as needed, movie rows always to the card.
        if (r != 0 || list?.layoutInfo?.visibleItemsInfo?.none { it.index == i } == true) list?.scrollToItem(i)
        if (!requestTwice(key)) return false
        // The focus moves start scroll animations. Set the final position directly.
        withFrameNanos { }
        if (r != 0) list?.scrollToItem(i)
        pinRow(r)
        return true
    }

    /** First favourite on Home, first app on Apps, or the page's tab when the page is empty. */
    fun focusFirst(page: Page = currentPage) {
        scope.launch {
            val key = if (page == Page.HOME) currentFavs.firstOrNull()?.let { RowKind.FAV.prefix + it.packageName } ?: HomeKey.ADD
            else currentAll.firstOrNull()?.let { RowKind.ALL.prefix + it.packageName }
            if (page != currentPage) {
                onPage(page)
                withFrameNanos { }
            }
            if (!focusKey(key)) {
                withFrameNanos { }
                runCatching { (if (page == Page.HOME) navHome else navApps).requestFocus() }
            }
        }
    }

    var closing by remember { mutableStateOf(false) }

    /** Closes the apps that wait in the background, and says how much memory that gave. */
    fun closeApps() {
        if (closing) return
        closing = true
        scope.launch {
            val mb = freeMemory(ctx, apps.map { it.packageName }) / (1024 * 1024)
            closing = false
            Toast.makeText(ctx, if (mb > 0) "Background apps closed. $mb MB freed." else "No background apps to close.", Toast.LENGTH_SHORT).show()
        }
    }

    // False until the first focus is set, and then whether anything on this screen has focus.
    var started by remember { mutableStateOf(false) }
    var hasFocus by remember { mutableStateOf(false) }

    // First show: go back to the card that had focus before (for example after Settings), else the first one.
    // On the very first start, wait until the default favourites are added.
    LaunchedEffect(settings.seeded) {
        if (!settings.seeded) return@LaunchedEffect
        if (!focusKey(lastFocus)) focusFirst()
        started = true
    }
    // An app can take the focused card off its row at any time. Go to the start of that row then, or to the first app.
    LaunchedEffect(rows, favs, askForRows) {
        if (!started) return@LaunchedEffect
        repeat(3) { withFrameNanos { } }
        if (hasFocus || editing != null) return@LaunchedEffect
        val row = currentRows.firstOrNull { lastFocus?.startsWith("row:${it.key}|") == true }
            ?: if (lastFocus == HomeKey.ALLOW) currentRows.firstOrNull() else null
        if (!focusKey(lastFocus) && !focusKey(row?.let { HomeKey.program(it, it.programs.first()) })) focusFirst()
    }
    var handledSignal by rememberSaveable { mutableIntStateOf(homeSignal) }
    LaunchedEffect(homeSignal) {
        if (homeSignal != handledSignal) {
            handledSignal = homeSignal
            editing = null
            focusFirst(Page.HOME)
        }
    }
    LaunchedEffect(pendingFocus) {
        val key = pendingFocus ?: return@LaunchedEffect
        if (!focusKey(key)) focusFirst()
        pendingFocus = null
    }
    // Back: on Apps, go to Home. On Home, go to the first favourite.
    BackHandler(enabled = editing == null) { focusFirst(Page.HOME) }

    Box(Modifier.fillMaxSize().onFocusChanged { hasFocus = it.hasFocus }) {
        val card: @Composable (AppEntry, RowKind) -> Unit = { app, kind ->
            val key = kind.prefix + app.packageName
            AppCard(
                app = app,
                label = app.label,
                showLabel = settings.showLabels,
                onClick = { ctx.startSafely(app.launchIntent()) },
                onLongClick = { editing = app to kind },
                onFocused = {
                    onLastFocus(key)
                    if (kind == RowKind.FAV) lastCards[FAVOURITES] = app.packageName
                },
                modifier = Modifier.focusRequester(req(key)).onGloballyPositioned { c ->
                    val r = c.boundsInWindow()
                    cardBounds[key] = IntRect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
                },
            )
        }
        // Pages fade and slide a little in the direction of the tab, instead of jumping.
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val dir = if (targetState == Page.APPS) 1 else -1
                (fadeIn(tween(240, delayMillis = 60)) + slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { dir * it / 14 }) togetherWith
                    (fadeOut(tween(140)) + slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -dir * it / 14 })
            },
            label = "page",
        ) { shown ->
            when (shown) {
                Page.HOME -> HomePage(
                    favs = favs,
                    rows = rows,
                    appOf = { byPkg[it] },
                    askForRows = askForRows,
                    state = homeState,
                    rowState = ::rowState,
                    lastCard = lastCards::get,
                    requester = ::req,
                    onRowFocused = ::pinRow,
                    onCardFocused = { key, row, item ->
                        onLastFocus(key)
                        if (row != null && item != null) lastCards[row] = item
                    },
                    onOpen = { p -> p.launchIntent(ctx.packageName)?.let { ctx.startSafely(it) } },
                    onAdd = onAddApps,
                    onAllow = onAllowRows,
                    onCustomize = onCustomize,
                    appCard = { card(it, RowKind.FAV) },
                )
                Page.APPS -> Box(Modifier.padding(top = TopArea)) { AppsPage(all, gridState, card) }
            }
        }
        // The top bar moves away together with the first row of Home.
        Box(
            // Home fills the whole screen, also behind the top bar, so Compose finds nothing "below" the bar by itself.
            Modifier.onKeyEvent { e ->
                if (page != Page.HOME || e.type != KeyEventType.KeyDown || e.key != Key.DirectionDown) return@onKeyEvent false
                val last = lastCards[FAVOURITES]
                val key = when {
                    favs.isEmpty() || last == HomeKey.ADD -> HomeKey.ADD
                    else -> RowKind.FAV.prefix + (favs.firstOrNull { it.packageName == last } ?: favs.first()).packageName
                }
                if (runCatching { req(key).requestFocus() }.isFailure) focusFirst(Page.HOME)
                true
            }.graphicsLayer {
                translationY = if (page == Page.APPS || homeState.layoutInfo.totalItemsCount == 0) 0f
                else homeState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.offset?.toFloat()?.coerceAtMost(0f) ?: -size.height
            },
        ) {
            // A black shade at the top, fading downwards, behind the time and date.
            Box(Modifier.fillMaxWidth().height(90.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent))))
            TopBar(
                speedInBits = settings.speedInBits,
                onFreeMemory = if (canFreeMemory) ::closeApps else null,
                onOpenLauncherSettings = onOpenSettings,
                tabs = { PageTabs(page = page, onSelect = onPage, homeReq = navHome, appsReq = navApps) },
                modifier = Modifier.padding(start = SideSpace, end = SideSpace, top = 24.dp),
            )
        }
    }

    editing?.let { (app, kind) ->
        val pkg = app.packageName
        val list = if (kind == RowKind.FAV) favs else all
        val pos = list.indexOfFirst { it.packageName == pkg }
        EditMenu(
            anchor = cardBounds[kind.prefix + pkg],
            onHome = kind == RowKind.FAV,
            isFavorite = pkg in settings.favorites,
            position = pos + 1,
            count = list.size,
            onDismiss = {
                editing = null
                pendingFocus = kind.prefix + pkg
            },
            onToggleFavorite = {
                val wasFav = pkg in settings.favorites
                update { s -> s.copy(favorites = if (wasFav) s.favorites - pkg else s.favorites + pkg) }
                editing = null
                if (wasFav && kind == RowKind.FAV) focusFirst() else pendingFocus = kind.prefix + pkg
            },
            onMove = { delta ->
                val keys = list.map { it.packageName }.toMutableList()
                val i = keys.indexOf(pkg)
                val j = i + delta
                if (kind == RowKind.FAV && i >= 0 && j in keys.indices) {
                    keys.add(j, keys.removeAt(i))
                    update { s -> s.copy(favorites = keys + s.favorites.filter { it !in keys }) }
                }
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
}

/** "Home | Apps" in the top bar. Moving focus onto a tab opens its page. The accent bar slides to the open tab. */
@Composable
private fun PageTabs(page: Page, onSelect: (Page) -> Unit, homeReq: FocusRequester, appsReq: FocusRequester) {
    val accent = LocalAccent.current
    val density = LocalDensity.current
    // Where each tab sits in the row, in pixels: start and width.
    val spots = remember { mutableStateMapOf<Page, Pair<Int, Int>>() }
    val spot = spots[page]
    // The bar spans the tab's name: the tab minus its side padding.
    val inset = with(density) { TabPadding.toPx() }
    val barX by animateFloatAsState(
        targetValue = spot?.let { it.first + inset } ?: 0f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "tab bar x",
    )
    val barW by animateFloatAsState(
        targetValue = spot?.let { it.second - 2 * inset } ?: 0f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "tab bar width",
    )
    Box(
        // Focus that comes into the tabs lands on the page that is open, not on the nearest tab.
        Modifier.focusProperties { onEnter = { runCatching { (if (page == Page.HOME) homeReq else appsReq).requestFocus() } } }
            .focusGroup(),
        contentAlignment = Alignment.BottomStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TabItem("Home", page == Page.HOME, homeReq, Modifier.onPlaced { spots[Page.HOME] = it.positionInParent().x.toInt() to it.size.width }) { onSelect(Page.HOME) }
            Text("|", fontSize = 14.sp, color = Pal.textDim.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 6.dp))
            TabItem("Apps", page == Page.APPS, appsReq, Modifier.onPlaced { spots[Page.APPS] = it.positionInParent().x.toInt() to it.size.width }) { onSelect(Page.APPS) }
        }
        if (spot != null) {
            Box(
                Modifier
                    .offset { IntOffset(barX.roundToInt(), -with(density) { 2.dp.roundToPx() }) }
                    .size(width = with(density) { barW.coerceAtLeast(0f).toDp() }, height = 2.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
        }
    }
}

private val TabPadding = 12.dp

@Composable
private fun TabItem(title: String, selected: Boolean, req: FocusRequester, modifier: Modifier, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onSelect,
        modifier = modifier.height(34.dp).focusRequester(req).onFocusChanged { if (it.isFocused) onSelect() },
        shape = ClickableSurfaceDefaults.shape(shape),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = if (selected) Pal.text else Pal.textDim,
            focusedContainerColor = Color.Transparent,
            focusedContentColor = Color.White,
            pressedContainerColor = Color.Transparent,
        ),
    ) {
        Box(Modifier.padding(horizontal = TabPadding).fillMaxHeight(), contentAlignment = Alignment.Center) {
            Text(title, fontSize = 16.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppsPage(all: List<AppEntry>, state: LazyGridState, card: @Composable (AppEntry, RowKind) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        if (all.isEmpty()) {
            Text("No apps.", fontSize = 16.sp, color = Pal.textDim, modifier = Modifier.padding(start = 48.dp, top = 16.dp))
        } else {
            LazyVerticalGrid(
                state = state,
                columns = GridCells.FixedSize(CardSize.widthDp.dp),
                modifier = Modifier.fillMaxSize().focusRestorer(),
                contentPadding = PaddingValues(start = SideSpace, end = SideSpace, top = 20.dp, bottom = 27.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                items(all.size, key = { all[it].packageName }) { card(all[it], RowKind.ALL) }
            }
        }
    }
}
