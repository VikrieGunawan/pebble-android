package com.pebble.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import android.view.KeyEvent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
private fun TvScreenHeader(
    icon: String,
    title: String,
    subtitle: String,
    actions: @Composable () -> Unit = {},
) {
    val tvP = rememberTvPalette()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp)
            .padding(top = 28.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = tvP.text,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                color = tvP.textMuted,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}

@Composable
private fun TvChip(
    label: String,
    selected: Boolean,
    icon: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            focused -> tvP.focusBg
            selected -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.28f)
            else -> tvP.chipBg
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvChipBg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            focused -> tvP.focusFg
            selected -> accent
            else -> tvP.text.copy(alpha = 0.88f)
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvChipFg",
    )
    Row(
        modifier
            .height(42.dp)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(21.dp))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(21.dp),
                accent = accent,
                idleBorder = if (selected) accent.copy(alpha = 0.62f) else tvP.cardBorder,
                borderWidth = 2.dp,
            )
            .tvClickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = fg)
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun TvEmptyState(icon: String, title: String, subtitle: String) {
    val tvP = rememberTvPalette()
    Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(tvP.chipBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
            }
            Text(title, color = tvP.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, color = tvP.textMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * Dedicated Android TV Search screen.
 * Navigating onto the search bar with the remote NEVER triggers the keyboard automatically;
 * users must explicitly press OK/Enter to type.
 */
@Composable
fun TvSearchScreen(
    prefs: Prefs,
    videos: List<Video>,
    query: String,
    onQuery: (String) -> Unit,
    onPlay: (Video, List<Video>) -> Unit,
    grid: LazyGridState = remember { LazyGridState() },
    topFocusReq: FocusRequester = remember { FocusRequester() },
) {
    val openMenu = LocalVideoMenu.current
    var filterTag by remember { mutableStateOf("all") }
    val resolutions = remember(videos) {
        videos.map { it.res }.filter { it.isNotBlank() }.distinct().sorted().take(6)
    }
    val results = remember(videos, query, filterTag) {
        videos.filter { v ->
            val matchQ = query.isBlank() || v.name.contains(query, true) || v.folder.contains(query, true)
            val matchF = filterTag == "all" || v.res.equals(filterTag, true)
            matchQ && matchF
        }
    }

    Column(Modifier.fillMaxSize()) {
        TvScreenHeader(
            icon = "search",
            title = t("Search"),
            subtitle = videoCount(results.size),
        )
        Box(Modifier.fillMaxWidth().padding(horizontal = 36.dp)) {
            TvTextField(
                value = query,
                onValueChange = onQuery,
                placeholder = t("Search your videos"),
                leadingIcon = "search",
                imeAction = ImeAction.Search,
                modifier = Modifier.fillMaxWidth().focusRequester(topFocusReq),
            )
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                TvChip(t("All"), filterTag == "all") { filterTag = "all" }
            }
            items(resolutions) { res ->
                TvChip(res, filterTag == res) { filterTag = if (filterTag == res) "all" else res }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (results.isEmpty()) {
            TvEmptyState("search", t("No results"), t("Try another word."))
        } else {
            LazyVerticalGrid(
                state = grid,
                columns = GridCells.Adaptive(tvCardMinWidth(prefs)),
                contentPadding = PaddingValues(horizontal = 36.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(results, key = { it.id }) { v ->
                    TvVideoCard(
                        v = v,
                        prog = prefs.progress[v.uri.toString()],
                        fav = v.uri.toString() in prefs.favs,
                        onClick = { onPlay(v, results) },
                        onMenu = { openMenu(v) },
                    )
                }
            }
        }
    }
}

private fun tvSegsOf(p: String?): List<String> = p?.split('/')?.filter { it.isNotBlank() } ?: emptyList()

private fun tvTreeAt(videos: List<Video>, at: String?): Pair<List<Pair<String, Int>>, List<Video>> {
    val base = tvSegsOf(at)
    val d = base.size
    val kids = LinkedHashMap<String, Int>()
    val direct = ArrayList<Video>()
    for (v in videos) {
        val s = tvSegsOf(v.path)
        if (s.size < d || s.subList(0, d) != base) continue
        if (s.size == d) direct += v else {
            val k = s.subList(0, d + 1).joinToString("/") + "/"
            kids[k] = (kids[k] ?: 0) + 1
        }
    }
    val sorted = kids.entries.sortedWith { x, y ->
        NaturalOrder.compare(x.key.trimEnd('/').substringAfterLast('/'), y.key.trimEnd('/').substringAfterLast('/'))
    }
    return sorted.map { it.key to it.value } to direct
}

@Composable
fun TvLibraryScreen(
    prefs: Prefs,
    store: Store,
    videos: List<Video>,
    folder: String?,
    onFolder: (String?) -> Unit,
    onPlay: (Video, List<Video>) -> Unit,
    gridFor: @Composable (String) -> LazyGridState,
    topFocusReq: FocusRequester = remember { FocusRequester() },
) {
    val scope = rememberCoroutineScope()
    val openMenu = LocalVideoMenu.current
    val openFolderMenu = LocalFolderMenu.current
    val sorts = listOf(t("Recently added"), t("Name"), t("Duration"), t("File size"))
    val (kids, direct) = remember(videos, folder) { tvTreeAt(videos, folder) }
    val curTitle = folder?.trimEnd('/')?.substringAfterLast('/')?.ifBlank { t("Library") } ?: t("Library")

    // Anchor focus onto the persistent top "All" chip BEFORE switching folders so removing the
    // old folder tile never drops fallback focus into the Sidebar at Frame 0.
    val backReq = remember { FocusRequester() }
    var folderChangeSeq by remember { mutableIntStateOf(0) }
    fun openFolderSafely(path: String?) {
        runCatching { topFocusReq.requestFocus() }
        folderChangeSeq++
        onFolder(path)
    }
    var lastSeenFolder by remember { mutableStateOf(folder) }
    LaunchedEffect(folder) {
        if (folder != lastSeenFolder) {
            lastSeenFolder = folder
            folderChangeSeq++
        }
    }

    Column(Modifier.fillMaxSize().focusGroup()) {
        TvScreenHeader(
            icon = "video_library",
            title = curTitle,
            subtitle = videoCount(direct.size + kids.sumOf { it.second }),
        ) {
            if (!folder.isNullOrBlank()) {
                TvActionPill(
                    text = t("Back"),
                    icon = "arrow_back",
                    modifier = Modifier.focusRequester(backReq),
                    height = 42.dp,
                    autoScroll = false,
                ) {
                    val segs = tvSegsOf(folder)
                    openFolderSafely(if (segs.size <= 1) null else segs.dropLast(1).joinToString("/") + "/")
                }
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                TvChip(
                    label = t("All"),
                    selected = folder.isNullOrBlank(),
                    icon = "folder",
                    modifier = Modifier.focusRequester(topFocusReq),
                ) { openFolderSafely(null) }
            }
            items(sorts.indices.toList()) { i ->
                TvChip(sorts[i], prefs.sort == i, icon = if (i == 0) "sort" else null) {
                    scope.launch { store.put(K.sort, i) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        key(folder ?: "") {
            val firstContentReq = remember { FocusRequester() }
            LaunchedEffect(folderChangeSeq) {
                if (folderChangeSeq > 0) {
                    val hasContent = kids.isNotEmpty() || direct.isNotEmpty()
                    val target = when {
                        hasContent -> firstContentReq
                        !folder.isNullOrBlank() -> backReq
                        else -> topFocusReq
                    }
                    repeat(8) {
                        withFrameNanos { }
                        if (runCatching { target.requestFocus() }.isSuccess) return@LaunchedEffect
                        delay(18)
                    }
                    runCatching { topFocusReq.requestFocus() }
                }
            }
            if (kids.isEmpty() && direct.isEmpty()) {
                TvEmptyState("video_library", t("No videos here"), t("Check Settings → Library for hidden folders."))
            } else {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val minW = tvCardMinWidth(prefs)
                    val availW = (maxWidth - 72.dp).coerceAtLeast(minW)
                    val cols = ((availW + 20.dp) / (minW + 20.dp)).toInt().coerceAtLeast(1)
                    LazyVerticalGrid(
                        state = gridFor(folder ?: ""),
                        columns = GridCells.Adaptive(minW),
                        contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (kids.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    items(kids.size, key = { kids[it].first }) { idx ->
                                        val (path, count) = kids[idx]
                                        TvFolderTile(
                                            name = path.trimEnd('/').substringAfterLast('/'),
                                            count = count,
                                            width = tvFolderTileWidth(prefs),
                                            modifier = (if (idx == 0) Modifier.focusRequester(firstContentReq) else Modifier)
                                                .focusProperties { up = topFocusReq },
                                            onMenu = { openFolderMenu(path) },
                                            onClick = { openFolderSafely(path) },
                                        )
                                    }
                                }
                            }
                        }
                        items(direct.size, key = { direct[it].id }) { idx ->
                            val v = direct[idx]
                            TvVideoCard(
                                v = v,
                                prog = prefs.progress[v.uri.toString()],
                                fav = v.uri.toString() in prefs.favs,
                                modifier = (if (kids.isEmpty() && idx == 0) Modifier.focusRequester(firstContentReq) else Modifier)
                                    .then(if (kids.isEmpty() && idx < cols) Modifier.focusProperties { up = topFocusReq } else Modifier),
                                onClick = { onPlay(v, direct) },
                                onMenu = { openMenu(v) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TvFavoritesScreen(
    prefs: Prefs,
    store: Store,
    favs: List<Video>,
    onPlay: (Video, List<Video>) -> Unit,
    grid: LazyGridState,
    topFocusReq: FocusRequester = remember { FocusRequester() },
) {
    val scope = rememberCoroutineScope()
    val openMenu = LocalVideoMenu.current
    var confirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TvScreenHeader(
            icon = "favorite",
            title = t("Favorites"),
            subtitle = t("{0} pinned videos", favs.size),
        ) {
            if (favs.isNotEmpty()) {
                TvActionPill(
                    text = t("Shuffle"),
                    icon = "shuffle",
                    height = 42.dp,
                    autoScroll = false,
                ) {
                    val l = favs.shuffled()
                    onPlay(l.first(), l)
                }
                TvActionPill(t("Play all"), "play_arrow", primary = true, height = 42.dp, autoScroll = false) {
                    onPlay(favs.first(), favs)
                }
                val tvP = rememberTvPalette()
                Box(
                    Modifier
                        .size(42.dp)
                        .tvFocusRing(CircleShape, focusedColor = tvP.focusBorder, focusedWidth = 2.dp)
                        .clip(CircleShape)
                        .background(tvP.chipBg)
                        .tvClickable { confirm = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon("delete_sweep", t("Clear all"), Modifier.size(20.dp), tint = tvP.text)
                }
            }
        }
        if (favs.isEmpty()) {
            TvEmptyState("favorite", t("No favorites yet"), t("Open a video menu and tap Favorite to pin it here."))
        } else {
            LazyVerticalGrid(
                state = grid,
                columns = GridCells.Adaptive(tvCardMinWidth(prefs)),
                contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(favs.size, key = { favs[it].id }) { idx ->
                    val v = favs[idx]
                    TvVideoCard(
                        v = v,
                        prog = prefs.progress[v.uri.toString()],
                        fav = true,
                        modifier = if (idx == 0) Modifier.focusRequester(topFocusReq) else Modifier,
                        onClick = { onPlay(v, favs) },
                        onMenu = { openMenu(v) },
                    )
                }
            }
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(t("Clear all favorites?")) },
        text = { Text(t("Your videos stay on the phone. Only the pins are removed.")) },
        confirmButton = { TextButton({ confirm = false; scope.launch { store.clearFavs() } }) { Text(t("Clear")) } },
        dismissButton = { TextButton({ confirm = false }) { Text(t("Cancel")) } },
    )
}

@Composable
fun TvHistoryScreen(
    prefs: Prefs,
    store: Store,
    list: List<Video>,
    onPlay: (Video, List<Video>) -> Unit,
    grid: LazyGridState,
    topFocusReq: FocusRequester = remember { FocusRequester() },
) {
    val scope = rememberCoroutineScope()
    val openMenu = LocalVideoMenu.current
    var confirm by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TvScreenHeader(
            icon = "history",
            title = t("History"),
            subtitle = t("Videos you started watching"),
        ) {
            if (list.isNotEmpty()) {
                TvActionPill(
                    text = t("Clear history"),
                    icon = "delete_sweep",
                    height = 42.dp,
                    autoScroll = false,
                ) { confirm = true }
            }
        }
        if (list.isEmpty()) {
            TvEmptyState("history", t("Nothing here yet"), t("Start a video and it will appear in your history."))
        } else {
            LazyVerticalGrid(
                state = grid,
                columns = GridCells.Adaptive(tvCardMinWidth(prefs)),
                contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(list.size, key = { list[it].id }) { idx ->
                    val v = list[idx]
                    TvVideoCard(
                        v = v,
                        prog = prefs.progress[v.uri.toString()],
                        fav = v.uri.toString() in prefs.favs,
                        modifier = if (idx == 0) Modifier.focusRequester(topFocusReq) else Modifier,
                        onClick = { onPlay(v, list) },
                        onMenu = { openMenu(v) },
                    )
                }
            }
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(t("Clear history?")) },
        text = { Text(t("Resume positions will be removed.")) },
        confirmButton = { TextButton({ confirm = false; scope.launch { store.clearHistory() } }) { Text(t("Clear")) } },
        dismissButton = { TextButton({ confirm = false }) { Text(t("Cancel")) } },
    )
}

/**
 * Two-pane Android TV / Google TV Settings screen.
 * Left pane shows focusable categories using the exact app icons;
 * right pane smoothly transitions the actual existing settings pages.
 */
@Composable
fun TvSettingsScreen(
    prefs: Prefs,
    store: Store,
    all: List<Video>,
    onRescan: () -> Unit,
    onClearAll: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    val cats = remember(prefs.lang) {
        listOf(
            Cat("appearance", "palette", t("Appearance"), t("Theme, colors and layout")),
            Cat("playback", "play_circle", t("Playback"), t("Autoplay, skipping and controls")),
            Cat("device", "smartphone", t("Device"), t("Brightness, volume and Bluetooth")),
            Cat("library", "video_library", t("Library"), t("Scanning and hidden folders")),
            Cat("data", "database", t("Data"), t("History, favorites and reset")),
            Cat("about", "info", t("About"), "Pebble Player"),
        )
    }
    var selectedId by remember { mutableStateOf("appearance") }
    val activeCat = cats.firstOrNull { it.id == selectedId } ?: cats.first()
    val catReqs = remember(cats.size) { List(cats.size) { FocusRequester() } }
    val currentSelectedId by rememberUpdatedState(selectedId)
    var focusedCatIdx by remember { mutableIntStateOf(-1) }
    var isCatInside by remember { mutableStateOf(false) }
    var redirectingCat by remember { mutableStateOf(false) }
    val detailScroll = rememberScrollState()
    val firstDetailReq = remember { FocusRequester() }
    var lastDetailReq by remember(selectedId) { mutableStateOf<FocusRequester?>(null) }
    var lockDetailScroll by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val detailSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(
            marginPx = with(density) { 26.dp.toPx() },
            lockScroll = { lockDetailScroll },
        )
    }
    LaunchedEffect(lockDetailScroll) {
        if (lockDetailScroll) {
            delay(180)
            lockDetailScroll = false
        }
    }
    LaunchedEffect(selectedId) {
        lockDetailScroll = false
        detailScroll.scrollTo(0)
    }

    Row(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 26.dp),
        horizontalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        // Left category pane — scrollable so About and bottom categories NEVER get cramped or clipped on 720p/540dp TVs.
        val catScroll = rememberScrollState()
        Column(
            Modifier
                .width(292.dp)
                .fillMaxHeight()
                .onPreviewKeyEvent { ev ->
                    if (!isCatInside || ev.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (ev.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            val cur = if (focusedCatIdx in catReqs.indices) focusedCatIdx
                            else cats.indexOfFirst { it.id == currentSelectedId }.coerceAtLeast(0)
                            val next = (cur + 1).coerceAtMost(catReqs.lastIndex)
                            focusedCatIdx = next
                            runCatching { catReqs[next].requestFocus() }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            val cur = if (focusedCatIdx in catReqs.indices) focusedCatIdx
                            else cats.indexOfFirst { it.id == currentSelectedId }.coerceAtLeast(0)
                            val prev = (cur - 1).coerceAtLeast(0)
                            focusedCatIdx = prev
                            runCatching { catReqs[prev].requestFocus() }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            // Always restore the exact last-focused item in this category (even if scroll == 0);
                            // falls back to item #0 if the user hasn't visited the right pane yet.
                            val target = lastDetailReq ?: firstDetailReq
                            if (detailScroll.value > 0) lockDetailScroll = true
                            if (runCatching { target.requestFocus() }.isFailure) {
                                runCatching { firstDetailReq.requestFocus() }
                            }
                            true
                        }
                        else -> false
                    }
                }
                .onFocusChanged { st ->
                    val now = st.hasFocus || st.isFocused
                    isCatInside = now
                    if (!now) focusedCatIdx = -1
                }
                .focusProperties {
                    onEnter = {
                        if (!isCatInside && !redirectingCat) {
                            redirectingCat = true
                            val idx = cats.indexOfFirst { it.id == currentSelectedId }.coerceAtLeast(0)
                            focusedCatIdx = idx
                            runCatching { catReqs[idx].requestFocus() }
                            redirectingCat = false
                        }
                    }
                }
                .focusGroup()
                .clip(RoundedCornerShape(28.dp))
                .background(tvP.panel)
                .border(1.dp, tvP.cardBorder, RoundedCornerShape(28.dp))
                .verticalScroll(catScroll)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(accent.copy(alpha = if (tvP.isLight) 0.16f else 0.24f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon("settings", null, Modifier.size(21.dp), tint = accent)
                }
                Text(t("Settings"), color = tvP.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(2.dp))
            cats.forEachIndexed { idx, cat ->
                val sel = cat.id == selectedId
                var focused by remember { mutableStateOf(false) }
                val bg by animateColorAsState(
                    targetValue = when {
                        focused -> tvP.focusBg
                        sel -> accent.copy(alpha = if (tvP.isLight) 0.14f else 0.22f)
                        else -> Color.Transparent
                    },
                    animationSpec = tween(if (lowRam) 0 else 130),
                    label = "tvSetCatBg",
                )
                val fg by animateColorAsState(
                    targetValue = when {
                        focused -> tvP.focusFg
                        sel -> accent
                        else -> tvP.text.copy(alpha = 0.88f)
                    },
                    animationSpec = tween(if (lowRam) 0 else 130),
                    label = "tvSetCatFg",
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .focusRequester(catReqs[idx])
                        .onFocusChanged {
                            val now = it.isFocused || it.hasFocus
                            focused = now
                            if (now) focusedCatIdx = idx
                        }
                        .tvAutoScroll(focused, extraPadDp = 24)
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .tvFocusHalo(
                            focused = focused,
                            shape = RoundedCornerShape(18.dp),
                            accent = accent,
                            idleBorder = if (sel) accent.copy(alpha = 0.4f) else Color.Transparent,
                            borderWidth = 2.dp,
                        )
                        .tvClickable { selectedId = cat.id }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(cat.icon, null, Modifier.size(21.dp), tint = fg)
                    Column(Modifier.weight(1f)) {
                        Text(cat.title, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            cat.sub,
                            color = fg.copy(alpha = if (focused) 0.84f else 0.62f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Right detail pane using dedicated non-jumping, auto-scrolling TV settings LazyColumn.
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(28.dp))
                .background(tvP.panel)
                .border(1.dp, tvP.cardBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Row(
                Modifier.padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = if (tvP.isLight) 0.16f else 0.22f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(activeCat.icon, null, Modifier.size(22.dp), tint = accent)
                }
                Column(Modifier.weight(1f)) {
                    Text(activeCat.title, color = tvP.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(activeCat.sub, color = tvP.textMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
            AnimatedContent(
                targetState = selectedId,
                modifier = Modifier
                    .weight(1f)
                    .onPreviewKeyEvent { ev ->
                        if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                            (ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_UP ||
                                ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN)
                        ) {
                            lockDetailScroll = false
                        }
                        false
                    },
                transitionSpec = {
                    if (lowRam) {
                        fadeIn(tween(80)) togetherWith fadeOut(tween(50))
                    } else {
                        (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                            slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 18 }) togetherWith
                            fadeOut(tween(120))
                    }
                },
                label = "tvSetPane",
            ) { id ->
                CompositionLocalProvider(
                    LocalBringIntoViewSpec provides detailSpec,
                    LocalTvPaneTracker provides { r -> lastDetailReq = r },
                ) {
                    TvSettingsPane(
                        categoryId = id,
                        prefs = prefs,
                        store = store,
                        all = all,
                        scrollState = detailScroll,
                        firstFocusReq = firstDetailReq,
                        onRescan = onRescan,
                        onClearAll = onClearAll,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TvPermissionPrompt(
    onAsk: () -> Unit,
    topFocusReq: FocusRequester = remember { FocusRequester() },
) {
    val tvP = rememberTvPalette()
    Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
            AppMark(96)
            Text(t("Let Pebble find your videos"), style = MaterialTheme.typography.headlineMedium, color = tvP.text, fontWeight = FontWeight.Bold)
            Text(t("Pebble only reads video files on this device. Nothing is uploaded."), color = tvP.textMuted)
            TvActionPill(
                text = t("Allow access"),
                icon = "check",
                primary = true,
                modifier = Modifier.focusRequester(topFocusReq),
                height = 54.dp,
                autoScroll = false,
                onClick = onAsk,
            )
        }
    }
}
