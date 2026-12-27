package com.pokerlanka.mixbox.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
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
import kotlinx.coroutines.launch
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.LauncherSettings
import com.pokerlanka.mixbox.launcherApp

enum class RowKind(val prefix: String) { FAV("fav:"), ALL("all:") }

/** The two pages behind the top bar tabs: Home shows the favourites, Apps shows all apps. */
enum class Page { HOME, APPS }

@Composable
fun HomeScreen(
    apps: List<AppEntry>,
    settings: LauncherSettings,
    homeSignal: Int,
    page: Page,
    onPage: (Page) -> Unit,
    lastFocus: String?,
    onLastFocus: (String) -> Unit,
    onOpenSettings: () -> Unit,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
) {
    val ctx = LocalContext.current
    val images = ctx.launcherApp.images
    val scope = rememberCoroutineScope()
    val currentPage by rememberUpdatedState(page)

    val visible = remember(apps, settings.hidden) { apps.filter { it.packageName !in settings.hidden } }
    val byPkg = remember(visible) { visible.associateBy { it.packageName } }
    val favs = remember(visible, settings.favorites) { settings.favorites.mapNotNull { byPkg[it] } }
    // Apps is always in alphabetical order.
    val all = remember(visible, settings.labels) { visible.sortedBy { settings.labelFor(it).lowercase() } }
    val currentFavs by rememberUpdatedState(favs)
    val currentAll by rememberUpdatedState(all)

    val requesters = remember { HashMap<String, FocusRequester>() }
    // Where each card is on screen, so that its menu can open next to it.
    val cardBounds = remember { HashMap<String, IntRect>() }
    fun req(key: String) = requesters.getOrPut(key) { FocusRequester() }
    val navHome = remember { FocusRequester() }
    val navApps = remember { FocusRequester() }
    val favState = rememberLazyListState()
    val gridState = rememberLazyGridState()

    var editing by remember { mutableStateOf<Pair<AppEntry, RowKind>?>(null) }
    var pendingFocus by remember { mutableStateOf<String?>(null) }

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

    /** Moves focus to a card, switching to its page first if needed. */
    suspend fun focusKey(key: String?): Boolean {
        if (key == null) return false
        val target = if (key.startsWith(RowKind.FAV.prefix)) Page.HOME else Page.APPS
        val list = if (target == Page.HOME) currentFavs else currentAll
        val i = list.indexOfFirst { key == (if (target == Page.HOME) RowKind.FAV else RowKind.ALL).prefix + it.packageName }
        if (i < 0) return false
        if (currentPage != target) {
            onPage(target)
            withFrameNanos { }
        }
        if (target == Page.HOME) {
            favState.scrollToItem(rowStart(favState, i))
            if (!requestTwice(key)) return false
            // The two focus moves start two scroll animations. Set the final position directly.
            withFrameNanos { }
            favState.scrollToItem(rowStart(favState, i))
        } else {
            gridState.scrollToItem(i)
            if (!requestTwice(key)) return false
        }
        return true
    }

    /** First favourite on Home, first app on Apps, or the page's tab when the page is empty. */
    fun focusFirst(page: Page = currentPage) {
        scope.launch {
            val key = if (page == Page.HOME) currentFavs.firstOrNull()?.let { RowKind.FAV.prefix + it.packageName }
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

    // First show: go back to the card that had focus before (for example after Settings), else the first one.
    // On the very first start, wait until the default favourites are added.
    LaunchedEffect(settings.seeded) {
        if (!settings.seeded) return@LaunchedEffect
        if (!focusKey(lastFocus)) focusFirst()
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

    // A black shade at the top, fading downwards, behind the time and date.
    Box(Modifier.fillMaxWidth().height(120.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent))))
    Column(Modifier.fillMaxSize().padding(top = 27.dp)) {
        TopBar(
            speedInBits = settings.speedInBits,
            onOpenLauncherSettings = onOpenSettings,
            tabs = { PageTabs(page = page, onSelect = onPage, homeReq = navHome, appsReq = navApps) },
            modifier = Modifier.padding(horizontal = 48.dp),
        )
        Spacer(Modifier.height(20.dp))
        run {
            val card: @Composable (AppEntry, RowKind) -> Unit = { app, kind ->
                val key = kind.prefix + app.packageName
                AppCard(
                    app = app,
                    label = settings.labelFor(app),
                    customBanner = settings.banners[app.packageName]?.let(images::bannerFile),
                    showLabel = settings.showLabels,
                    onClick = { ctx.startSafely(app.launchIntent()) },
                    onLongClick = { editing = app to kind },
                    onFocused = { onLastFocus(key) },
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
                    Page.HOME -> FavouritesPage(favs, favState, card)
                    Page.APPS -> AppsPage(all, gridState, settings.showLabels, card)
                }
            }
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

/** Where the row should start so that card [i] is in view: at the beginning when the card fits on the first screen. */
private fun rowStart(state: LazyListState, i: Int): Int {
    val info = state.layoutInfo
    val item = info.visibleItemsInfo.firstOrNull() ?: return 0
    val step = item.size + info.mainAxisItemSpacing
    val fits = if (step > 0) (info.viewportEndOffset - info.beforeContentPadding) / step else 0
    return if (i < fits) 0 else (i - 1).coerceAtLeast(0)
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
            Text("|", fontSize = 22.sp, color = Pal.textDim.copy(alpha = 0.5f), modifier = Modifier.padding(horizontal = 6.dp))
            TabItem("Apps", page == Page.APPS, appsReq, Modifier.onPlaced { spots[Page.APPS] = it.positionInParent().x.toInt() to it.size.width }) { onSelect(Page.APPS) }
        }
        if (spot != null) {
            Box(
                Modifier
                    .offset { IntOffset(barX.roundToInt(), -with(density) { 5.dp.roundToPx() }) }
                    .size(width = with(density) { barW.coerceAtLeast(0f).toDp() }, height = 3.dp)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
        }
    }
}

private val TabPadding = 18.dp

@Composable
private fun TabItem(title: String, selected: Boolean, req: FocusRequester, modifier: Modifier, onSelect: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Surface(
        onClick = onSelect,
        modifier = modifier.height(48.dp).focusRequester(req).onFocusChanged { if (it.isFocused) onSelect() },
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
            Text(title, fontSize = 20.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun FavouritesPage(favs: List<AppEntry>, state: LazyListState, card: @Composable (AppEntry, RowKind) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (favs.isEmpty()) {
            Text(
                "Long-press OK on an app in Apps to add it here.", fontSize = 16.sp, color = Pal.textDim,
                modifier = Modifier.padding(start = 48.dp, top = 16.dp),
            )
        } else {
            LazyRow(
                state = state,
                modifier = Modifier.fillMaxWidth().focusRestorer(),
                contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 20.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(favs, key = { it.packageName }) { card(it, RowKind.FAV) }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun AppsPage(all: List<AppEntry>, state: LazyGridState, showLabels: Boolean, card: @Composable (AppEntry, RowKind) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        if (all.isEmpty()) {
            Text("No apps.", fontSize = 16.sp, color = Pal.textDim, modifier = Modifier.padding(start = 48.dp, top = 16.dp))
        } else {
            LazyVerticalGrid(
                state = state,
                columns = GridCells.FixedSize(CardSize.widthDp.dp),
                modifier = Modifier.fillMaxSize().focusRestorer(),
                contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 20.dp, bottom = 27.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalArrangement = Arrangement.spacedBy(if (showLabels) 12.dp else 20.dp),
            ) {
                items(all.size, key = { all[it].packageName }) { card(all[it], RowKind.ALL) }
            }
        }
    }
}
