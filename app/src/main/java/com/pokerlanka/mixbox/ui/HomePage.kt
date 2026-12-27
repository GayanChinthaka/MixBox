package com.pokerlanka.mixbox.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.pokerlanka.mixbox.data.AppEntry
import com.pokerlanka.mixbox.data.HomeRow
import com.pokerlanka.mixbox.data.Program

/** Focus keys of the single buttons on Home. The keys of cards start with "fav:", "all:" or "row:". */
object HomeKey {
    const val ADD = "btn:add"
    const val ALLOW = "btn:allow"
    const val CUSTOMIZE = "btn:customize"
    fun program(row: String, program: String) = "row:$row|$program"
    fun program(row: HomeRow, program: Program) = program(row.key, program.key)
}

/** Height of the top bar with the space around it. Home scrolls under it and takes it along. */
val TopArea = 108.dp

/** Keeps the focused movie in place at the left edge, so that the row moves and not the focus. */
@Composable
private fun rememberStartSpec(): BringIntoViewSpec {
    val start = with(LocalDensity.current) { SideSpace.toPx() }
    return remember(start) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = offset - start
        }
    }
}

/** For the favourites: focus moves along the row, which scrolls only when a card is not fully on screen. */
@Composable
private fun rememberInsideSpec(): BringIntoViewSpec {
    val side = with(LocalDensity.current) { SideSpace.toPx() }
    return remember(side) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = when {
                offset < side -> offset - side
                offset + size > containerSize - side -> offset + size - (containerSize - side)
                else -> 0f
            }
        }
    }
}

/** Up and down are done row by row in HomeScreen, so a focused card must not scroll the page by itself. */
private val NoScrollSpec = object : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = 0f
}

@Composable
fun HomePage(
    favs: List<AppEntry>,
    rows: List<HomeRow>,
    appOf: (String) -> AppEntry?,
    askForRows: Boolean,
    state: LazyListState,
    rowState: (String) -> LazyListState,
    lastCard: (String) -> String?,
    requester: (String) -> FocusRequester,
    onRowFocused: (index: Int) -> Unit,
    /** The focus key of a card or button, and for a card its row and its key in that row. */
    onCardFocused: (key: String, row: String?, item: String?) -> Unit,
    onOpen: (Program) -> Unit,
    onAdd: () -> Unit,
    onAllow: () -> Unit,
    onCustomize: () -> Unit,
    appCard: @Composable (AppEntry) -> Unit,
) {
    val startSpec = rememberStartSpec()
    val insideSpec = rememberInsideSpec()
    val screenWidth = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    CompositionLocalProvider(LocalBringIntoViewSpec provides NoScrollSpec) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = TopArea, bottom = 40.dp)) {
            item(key = FAVOURITES) {
                val enter = { item: String -> requester(if (item == HomeKey.ADD) item else RowKind.FAV.prefix + item) }
                CardRow("Favourite Apps", rowState(FAVOURITES), { lastCard(FAVOURITES) }, enter, insideSpec, SideSpace, AppRowGap, AppRowGap, onFocused = { onRowFocused(0) }) {
                    items(favs, key = { it.packageName }) { appCard(it) }
                    item(key = HomeKey.ADD) {
                        FocusCard(
                            width = CardSize.widthDp.dp,
                            height = CardSize.heightDp.dp,
                            onClick = onAdd,
                            onFocused = { onCardFocused(HomeKey.ADD, FAVOURITES, HomeKey.ADD) },
                            modifier = Modifier.focusRequester(requester(HomeKey.ADD)),
                            below = { focused, amount -> CardName("Add app", focused, false, amount) },
                        ) {
                            Box(Modifier.fillMaxSize().background(Pal.surfaceHi), contentAlignment = Alignment.Center) { GlyphIcon(Glyph.PLUS, size = 26.dp) }
                        }
                    }
                }
            }
            rows.forEachIndexed { i, row ->
                item(key = row.key, contentType = "programs") {
                    val height = if (row.programs.all { it.poster == null }) ShortcutHeight else ProgramHeight
                    // Enough empty space at the end that the last card can come to the left edge too.
                    val end = (screenWidth - SideSpace - height * row.programs.last().shownRatio).coerceAtLeast(SideSpace)
                    val enter = { item: String -> requester(HomeKey.program(row.key, item)) }
                    CardRow(row.title, rowState(row.key), { lastCard(row.key) }, enter, startSpec, end, RowGap, ProgramTextSpace, onFocused = { onRowFocused(i + 1) }) {
                        items(row.programs, key = { it.key }) { program ->
                            val key = HomeKey.program(row, program)
                            ProgramCard(
                                program = program,
                                app = appOf(row.packageName),
                                height = height,
                                onClick = { onOpen(program) },
                                onFocused = { onCardFocused(key, row.key, program.key) },
                                modifier = Modifier.focusRequester(requester(key)),
                            )
                        }
                    }
                }
            }
            if (askForRows) {
                item(key = HomeKey.ALLOW) {
                    WideButton(
                        Glyph.PLAY, "Show movies and shows from your apps", "Continue watching, trending and more. Android asks you to allow it.",
                        Modifier.focusRequester(requester(HomeKey.ALLOW)), onAllow,
                    ) { onRowFocused(rows.size + 1); onCardFocused(HomeKey.ALLOW, null, null) }
                }
            }
            item(key = HomeKey.CUSTOMIZE) {
                WideButton(
                    Glyph.TUNE, "Customize Home", "Choose the rows on Home and their order",
                    Modifier.focusRequester(requester(HomeKey.CUSTOMIZE)), onCustomize,
                ) { onRowFocused(rows.size + (if (askForRows) 2 else 1)); onCardFocused(HomeKey.CUSTOMIZE, null, null) }
            }
        }
    }
}

private val AppRowGap = 0.dp

const val FAVOURITES = "favourites"

/**
 * A row title and its cards. The row that has no focus is dimmed.
 *
 * Up and down enter the row at the card that had focus last, [last], or at the first one on screen. Compose's
 * focusRestorer cannot do this here: when the row was off screen in between, it picks a wrong card.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CardRow(
    title: String,
    state: LazyListState,
    last: () -> String?,
    card: (item: String) -> FocusRequester,
    spec: BringIntoViewSpec,
    endSpace: Dp,
    /** Space under the cards while the row has no focus, and while it has. */
    restSpace: Dp,
    focusSpace: Dp,
    onFocused: () -> Unit,
    cards: LazyListScope.() -> Unit,
) {
    val lastNow by rememberUpdatedState(last)
    val cardNow by rememberUpdatedState(card)
    var active by remember { mutableStateOf(false) }
    val light by animateFloatAsState(if (active) 1f else 0.62f, tween(260, easing = FastOutSlowInEasing), label = "row light")
    val space by animateDpAsState(if (active) focusSpace else restSpace, tween(260, easing = FastOutSlowInEasing), label = "row space")
    Column(
        Modifier
            .fillMaxWidth()
            .onFocusChanged {
                if (it.hasFocus && !active) onFocused()
                active = it.hasFocus
            }
            // ModulateAlpha needs no extra buffer, which is slow on the TV's GPU.
            .graphicsLayer { alpha = light; compositingStrategy = CompositingStrategy.ModulateAlpha },
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Pal.text, maxLines = 1, modifier = Modifier.padding(start = SideSpace, end = SideSpace))
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            LazyRow(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    // The row always has room for the text of the focused card, because a row cuts off what is outside it.
                    // It only claims [space] of that room. Read here, so that each frame measures but does not compose again.
                    .layout { m, c ->
                        val p = m.measure(c)
                        layout(p.width, p.height - focusSpace.roundToPx() + space.roundToPx()) { p.place(0, 0) }
                    }
                    .focusProperties {
                        // At the end of a row, left and right must not jump to the top bar or to another row.
                        onExit = {
                            if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Right) cancelFocusChange()
                        }
                        onEnter = {
                            if (requestedFocusDirection == FocusDirection.Up || requestedFocusDirection == FocusDirection.Down) {
                                val before = lastNow()
                                val onScreen = state.layoutInfo.visibleItemsInfo
                                val item = onScreen.firstOrNull { it.key == before } ?: onScreen.firstOrNull { it.offset >= 0 }
                                if (item != null) runCatching { cardNow(item.key as String).requestFocus() }
                            }
                        }
                    }
                    .focusGroup(),
                contentPadding = PaddingValues(start = SideSpace, end = endSpace, top = 15.dp, bottom = focusSpace),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = cards,
            )
        }
    }
}

@Composable
private fun WideButton(glyph: Glyph, title: String, about: String, modifier: Modifier, onClick: () -> Unit, onFocused: () -> Unit) {
    val accent = LocalAccent.current
    Surface(
        onClick = onClick,
        modifier = modifier.padding(start = SideSpace, top = 6.dp, bottom = 10.dp).width(320.dp).onFocusChanged { if (it.isFocused) onFocused() },
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Pal.chip,
            contentColor = Pal.text,
            focusedContainerColor = accent,
            focusedContentColor = Color.Black,
            pressedContainerColor = accent,
            pressedContentColor = Color.Black,
        ),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(glyph, size = 20.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(about, fontSize = 11.sp)
            }
        }
    }
}
