package com.pebble.player.ui

import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebble.player.data.Prefs
import com.pebble.player.data.Prog
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import java.util.UUID

private data class TvNavItem(val id: Int, val icon: String, val label: String)

private val TV_NAV_ITEMS
    get() = listOf(
        TvNavItem(5, "search", t("Search")),
        TvNavItem(0, "home", t("Home")),
        TvNavItem(1, "video_library", t("Library")),
        TvNavItem(2, "favorite", t("Favorites")),
        TvNavItem(3, "history", t("History")),
        TvNavItem(6, "devices", t("Cast to TV")),
        TvNavItem(4, "settings", t("Settings")),
    )

/**
 * Full Leanback Android TV / Google TV shell.
 * Replaces the phone/tablet top bar and rail with an auto-expanding dark TV sidebar,
 * edge-to-edge cinematic hero showcase, horizontal carousels, OK-to-type TV search,
 * and two-pane TV settings.
 */
@Composable
fun TvShell(
    prefs: Prefs,
    store: Store,
    all: List<Video>,
    visible: List<Video>,
    tab: Int,
    onTab: (Int) -> Unit,
    libFolder: String?,
    onOpenFolder: (String?) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    granted: Boolean,
    scanned: Boolean,
    onRefresh: () -> Unit,
    onAskPerm: () -> Unit,
    onProfile: () -> Unit,
    onPlay: (Video, List<Video>) -> Unit,
    onClearAll: () -> Unit,
    favGrid: LazyGridState,
    histGrid: LazyGridState,
    libGridFor: @Composable (String) -> LazyGridState,
    isPlayerOpen: Boolean = false,
    restoreFocusSeq: Int = 0,
    castReceiver: com.pebble.player.cast.TvCastReceiver? = null,
) {
    val lowRam = LocalLowRam.current
    val tvP = rememberTvPalette()
    val videoFocus = LocalTvVideoFocus.current
    var sidebarExpanded by remember { mutableStateOf(false) }
    var openSidebarSeq by remember { mutableIntStateOf(0) }
    var restoringFromPlayer by remember { mutableStateOf(false) }
    var ignoreBackAfterPlayer by remember { mutableStateOf(false) }
    val homeList = rememberLazyListState()
    val searchGrid = rememberLazyGridState()
    val curLibGrid = libGridFor(libFolder ?: "")
    val topFocusReq = remember { FocusRequester() }
    val emptyAnchorReq = remember { FocusRequester() }

    // Returning from video playback: keep Sidebar closed, ignore any trailing Back press,
    // and restore focus right back onto the exact video card that was played.
    LaunchedEffect(restoreFocusSeq) {
        if (restoreFocusSeq > 0) {
            restoringFromPlayer = true
            ignoreBackAfterPlayer = true
            sidebarExpanded = false
            repeat(6) {
                withFrameNanos { }
                val ok = videoFocus?.requestRestore() == true
                if (ok) {
                    delay(180)
                    restoringFromPlayer = false
                    delay(140)
                    ignoreBackAfterPlayer = false
                    return@LaunchedEffect
                }
                delay(18)
            }
            runCatching { topFocusReq.requestFocus() }
            delay(180)
            restoringFromPlayer = false
            delay(140)
            ignoreBackAfterPlayer = false
        }
    }

    val favsList = remember(visible, prefs.favs) { visible.filter { it.uri.toString() in prefs.favs } }
    val histList = remember(visible, prefs.progress) {
        visible.filter { it.uri.toString() in prefs.progress }
            .sortedByDescending { prefs.progress[it.uri.toString()]?.ts ?: 0L }
    }
    val isCurTabEmpty = granted && scanned && when (tab) {
        2 -> favsList.isEmpty()
        3 -> histList.isEmpty()
        else -> false
    }
    val isCurTabScrolled = when (tab) {
        0 -> homeList.firstVisibleItemIndex > 0 || homeList.firstVisibleItemScrollOffset > 0
        1 -> curLibGrid.firstVisibleItemIndex > 0 || curLibGrid.firstVisibleItemScrollOffset > 0
        2 -> favGrid.firstVisibleItemIndex > 0 || favGrid.firstVisibleItemScrollOffset > 0
        3 -> histGrid.firstVisibleItemIndex > 0 || histGrid.firstVisibleItemScrollOffset > 0
        5 -> searchGrid.firstVisibleItemIndex > 0 || searchGrid.firstVisibleItemScrollOffset > 0
        else -> false
    }

    // Back behavior: disabled while player is open or immediately closing so exiting video never pops Sidebar.
    BackHandler(!isPlayerOpen && !ignoreBackAfterPlayer && !sidebarExpanded) {
        if (tab == 1 && !libFolder.isNullOrBlank()) {
            runCatching { topFocusReq.requestFocus() }
            val segs = libFolder.split('/').filter { it.isNotBlank() }
            onOpenFolder(if (segs.size <= 1) null else segs.dropLast(1).joinToString("/") + "/")
        } else {
            openSidebarSeq++
        }
    }
    BackHandler(!isPlayerOpen && !ignoreBackAfterPlayer && sidebarExpanded && tab != 0) {
        if (tab == 1 && !libFolder.isNullOrBlank()) {
            runCatching { topFocusReq.requestFocus() }
            val segs = libFolder.split('/').filter { it.isNotBlank() }
            onOpenFolder(if (segs.size <= 1) null else segs.dropLast(1).joinToString("/") + "/")
        } else {
            onTab(0)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(tvP.bg),
    ) {
        // Content viewport sits behind the expandable TV sidebar with collapsed left inset.
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 76.dp),
        ) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    if (lowRam) {
                        fadeIn(tween(80)) togetherWith fadeOut(tween(60))
                    } else {
                        (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 28 }) togetherWith
                            fadeOut(tween(150))
                    }
                },
                label = "tvScreen",
            ) { curTab ->
                when {
                    curTab == 4 -> TvSettingsScreen(prefs, store, all, onRefresh, onClearAll)
                    curTab == 6 && castReceiver != null -> TvCastScreen(
                        receiver = castReceiver,
                        topFocusReq = topFocusReq,
                        onPlayLast = { payload ->
                            val v = payload.toVideo()
                            onPlay(v, listOf(v))
                        },
                    )
                    !granted -> TvPermissionPrompt(onAskPerm, topFocusReq = topFocusReq)
                    !scanned -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(56.dp), color = MaterialTheme.colorScheme.primary, strokeWidth = 5.dp)
                    }
                    curTab == 0 -> TvHomeScreen(
                        prefs = prefs,
                        videos = visible,
                        listState = homeList,
                        topFocusReq = topFocusReq,
                        onRefresh = onRefresh,
                        onPlay = onPlay,
                        onOpenFolder = { f ->
                            onOpenFolder(f)
                            onTab(1)
                        },
                    )
                    curTab == 1 -> TvLibraryScreen(
                        prefs = prefs,
                        store = store,
                        videos = visible,
                        folder = libFolder,
                        onFolder = onOpenFolder,
                        onPlay = onPlay,
                        gridFor = libGridFor,
                        topFocusReq = topFocusReq,
                    )
                    curTab == 2 -> Box(Modifier.fillMaxSize()) {
                        TvFavoritesScreen(
                            prefs = prefs,
                            store = store,
                            favs = favsList,
                            onPlay = onPlay,
                            grid = favGrid,
                            topFocusReq = topFocusReq,
                        )
                        if (favsList.isEmpty()) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .focusRequester(emptyAnchorReq)
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                            ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                                        ) {
                                            openSidebarSeq++
                                            true
                                        } else false
                                    }
                                    .focusable(),
                            )
                        }
                    }
                    curTab == 3 -> Box(Modifier.fillMaxSize()) {
                        TvHistoryScreen(
                            prefs = prefs,
                            store = store,
                            list = histList,
                            onPlay = onPlay,
                            grid = histGrid,
                            topFocusReq = topFocusReq,
                        )
                        if (histList.isEmpty()) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .focusRequester(emptyAnchorReq)
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                            ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                                        ) {
                                            openSidebarSeq++
                                            true
                                        } else false
                                    }
                                    .focusable(),
                            )
                        }
                    }
                    else -> TvSearchScreen(
                        prefs = prefs,
                        videos = visible,
                        query = query,
                        onQuery = onQuery,
                        onPlay = onPlay,
                        grid = searchGrid,
                        topFocusReq = topFocusReq,
                    )
                }
            }
        }

        // Smooth dim scrim right behind the sidebar when expanded via D-pad focus.
        val scrimAlpha by animateFloatAsState(
            targetValue = if (sidebarExpanded) 0.52f else 0f,
            animationSpec = tween(if (lowRam) 0 else 200),
            label = "tvSideScrim",
        )
        if (scrimAlpha > 0.01f) {
            val scrimBase = if (tvP.isLight) tvP.text.copy(alpha = 0.25f) else Color.Black
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to scrimBase.copy(alpha = scrimAlpha * (if (tvP.isLight) 0.5f else 1.4f)),
                            0.45f to scrimBase.copy(alpha = scrimAlpha * (if (tvP.isLight) 0.18f else 0.5f)),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }

        // Auto-expanding Leanback Left Navigation Sidebar using exact in-app icons.
        TvSidebar(
            activeTab = tab,
            profile = prefs.profile,
            expanded = sidebarExpanded,
            openTrigger = openSidebarSeq,
            suppressAutoExpand = isPlayerOpen || restoringFromPlayer,
            onExpandedChange = { sidebarExpanded = it },
            onSelectTab = onTab,
            onProfile = onProfile,
            onDpadRightFromNav = {
                when {
                    tab == 4 -> false
                    tab == 6 -> {
                        runCatching { topFocusReq.requestFocus() }
                        true
                    }
                    isCurTabEmpty -> {
                        runCatching { emptyAnchorReq.requestFocus() }
                        true
                    }
                    !isCurTabScrolled && scanned -> {
                        runCatching { topFocusReq.requestFocus() }
                        true
                    }
                    else -> false
                }
            },
        )
    }
}

@Composable
private fun TvSidebar(
    activeTab: Int,
    profile: com.pebble.player.data.Profile,
    expanded: Boolean,
    openTrigger: Int,
    suppressAutoExpand: Boolean = false,
    onExpandedChange: (Boolean) -> Unit,
    onSelectTab: (Int) -> Unit,
    onProfile: () -> Unit,
    onDpadRightFromNav: () -> Boolean,
) {
    val lowRam = LocalLowRam.current
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val navItems = TV_NAV_ITEMS
    val allReqs = remember(navItems.size) { List(navItems.size + 1) { FocusRequester() } }
    val profileIdx = navItems.size
    val currentActiveTab by rememberUpdatedState(activeTab)
    var focusedIdx by remember { mutableIntStateOf(-1) }
    var isInside by remember { mutableStateOf(false) }
    var redirecting by remember { mutableStateOf(false) }

    LaunchedEffect(openTrigger) {
        if (openTrigger > 0) {
            val idx = navItems.indexOfFirst { it.id == currentActiveTab }.coerceAtLeast(0)
            focusedIdx = idx
            onExpandedChange(true)
            delay(30)
            runCatching { allReqs[idx].requestFocus() }
        }
    }

    val width by animateDpAsState(
        targetValue = if (expanded) 268.dp else 76.dp,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.82f, stiffness = 360f),
        label = "tvSidebarW",
    )
    val labelAlpha by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(if (lowRam) 0 else 180),
        label = "tvSidebarLabelA",
    )

    Column(
        Modifier
            .width(width)
            .fillMaxHeight()
            .onPreviewKeyEvent { ev ->
                if (!isInside || ev.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        val cur = if (focusedIdx in allReqs.indices) focusedIdx
                        else navItems.indexOfFirst { it.id == currentActiveTab }.coerceAtLeast(0)
                        val next = (cur + 1).coerceAtMost(profileIdx)
                        focusedIdx = next
                        runCatching { allReqs[next].requestFocus() }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        val cur = if (focusedIdx in allReqs.indices) focusedIdx
                        else navItems.indexOfFirst { it.id == currentActiveTab }.coerceAtLeast(0)
                        val prev = (cur - 1).coerceAtLeast(0)
                        focusedIdx = prev
                        runCatching { allReqs[prev].requestFocus() }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        // Scroll-aware top focus / empty-tab collapse applies to nav items only (NOT Profile).
                        if (focusedIdx in navItems.indices) onDpadRightFromNav() else false
                    }
                    else -> false
                }
            }
            .onFocusChanged { st ->
                val now = st.hasFocus || st.isFocused
                if (now && suppressAutoExpand) return@onFocusChanged
                isInside = now
                if (!now) focusedIdx = -1
                onExpandedChange(now)
            }
            .focusProperties {
                onEnter = {
                    if (!suppressAutoExpand && !isInside && !redirecting) {
                        redirecting = true
                        val idx = navItems.indexOfFirst { it.id == currentActiveTab }.coerceAtLeast(0)
                        focusedIdx = idx
                        runCatching { allReqs[idx].requestFocus() }
                        redirecting = false
                    }
                }
            }
            .focusGroup()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        tvP.panel.copy(alpha = if (expanded) 0.98f else 0.92f),
                        tvP.panel.copy(alpha = if (expanded) 0.92f else 0.72f),
                    ),
                ),
            )
            .padding(vertical = 22.dp, horizontal = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Brand header using the exact Pebble StaticMark app icon.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                StaticMark(38.dp)
            }
            if (expanded) {
                Text(
                    "Pebble",
                    color = tvP.text,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer { alpha = labelAlpha },
                )
            }
        }

        // Primary vertical TV navigation list.
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            navItems.forEachIndexed { idx, item ->
                val selected = activeTab == item.id
                var focused by remember { mutableStateOf(false) }
                val bg by animateColorAsState(
                    targetValue = when {
                        focused -> tvP.focusBg
                        selected -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.24f)
                        else -> Color.Transparent
                    },
                    animationSpec = tween(if (lowRam) 0 else 140),
                    label = "tvNavBg",
                )
                val fg by animateColorAsState(
                    targetValue = when {
                        focused -> tvP.focusFg
                        selected -> accent
                        else -> tvP.textMuted
                    },
                    animationSpec = tween(if (lowRam) 0 else 140),
                    label = "tvNavFg",
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .focusRequester(allReqs[idx])
                        .onFocusChanged {
                            val now = it.isFocused || it.hasFocus
                            focused = now
                            if (now) focusedIdx = idx
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(bg)
                        .tvFocusHalo(
                            focused = focused,
                            shape = RoundedCornerShape(24.dp),
                            accent = accent,
                            idleBorder = Color.Transparent,
                            borderWidth = 2.dp,
                        )
                        .tvClickable { onSelectTab(item.id) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(item.icon, item.label, Modifier.requiredSize(24.dp), tint = fg)
                    }
                    if (expanded) {
                        Text(
                            item.label,
                            color = fg,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 2,
                            modifier = Modifier
                                .padding(end = 14.dp)
                                .graphicsLayer { alpha = labelAlpha },
                        )
                    }
                }
            }
        }

        // Profile button at bottom using a guaranteed circular Avatar slot.
        var profFocused by remember { mutableStateOf(false) }
        Row(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .focusRequester(allReqs[profileIdx])
                .onFocusChanged {
                    val now = it.isFocused || it.hasFocus
                    profFocused = now
                    if (now) focusedIdx = profileIdx
                }
                .clip(RoundedCornerShape(24.dp))
                .background(if (profFocused) tvP.focusBg else Color.Transparent)
                .tvFocusHalo(
                    focused = profFocused,
                    shape = RoundedCornerShape(24.dp),
                    accent = accent,
                    idleBorder = Color.Transparent,
                    borderWidth = 2.dp,
                )
                .tvClickable(onClick = onProfile),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Avatar(profile, 34.dp, Modifier.requiredSize(34.dp).clip(CircleShape))
            }
            if (expanded) {
                Text(
                    profile.name.ifBlank { t("Your profile") },
                    color = if (profFocused) tvP.focusFg else tvP.text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(end = 14.dp)
                        .graphicsLayer { alpha = labelAlpha },
                )
            }
        }
    }
}

@Composable
private fun TvHomeScreen(
    prefs: Prefs,
    videos: List<Video>,
    listState: LazyListState,
    topFocusReq: FocusRequester,
    onRefresh: () -> Unit,
    onPlay: (Video, List<Video>) -> Unit,
    onOpenFolder: (String?) -> Unit,
) {
    val openMenu = LocalVideoMenu.current
    val openFolderMenu = LocalFolderMenu.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var heroBtnsFocused by remember { mutableStateOf(false) }
    val heroLockSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(
            marginPx = with(density) { 18.dp.toPx() },
            lockScroll = { heroBtnsFocused },
        )
    }
    val scrollToTop: () -> Unit = {
        scope.launch {
            if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                listState.animateScrollToItem(0, 0)
            }
        }
    }
    val cont = remember(videos, prefs.progress) {
        videos.filter { v -> prefs.progress[v.uri.toString()]?.let { it.dur > 0 && it.pos in 3000 until it.dur - 5000 } == true }
            .sortedByDescending { prefs.progress[it.uri.toString()]?.ts ?: 0L }
    }
    val recent = remember(videos) { videos.sortedByDescending { it.added }.take(16) }
    val favs = remember(videos, prefs.favs) { videos.filter { it.uri.toString() in prefs.favs } }
    val folders = remember(videos, prefs.sort) {
        val grouped = videos.groupBy { it.path }
        val entries = grouped.entries.map { (path, list) ->
            Triple(path, list.size, list)
        }
        val sorted = when (prefs.sort) {
            1 -> entries.sortedWith { a, b ->
                NaturalOrder.compare(
                    a.first.trimEnd('/').substringAfterLast('/'),
                    b.first.trimEnd('/').substringAfterLast('/'),
                )
            }
            2 -> entries.sortedByDescending { e -> e.third.sumOf { it.dur } }
            3 -> entries.sortedByDescending { e -> e.third.sumOf { it.size } }
            else -> entries.sortedByDescending { it.second }
        }
        sorted.take(12).map { it.first to it.second }
    }
    val homeCardW = tvHomeCardWidth(prefs)
    val folderTileW = tvFolderTileWidth(prefs)

    var focusedHero by remember { mutableStateOf<Video?>(null) }
    val hero = focusedHero ?: cont.firstOrNull() ?: recent.firstOrNull()

    val tvP = rememberTvPalette()
    if (videos.isEmpty() || hero == null) {
        Box(Modifier.fillMaxSize().padding(48.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(
                    Modifier.size(84.dp).clip(RoundedCornerShape(26.dp)).background(tvP.card),
                    contentAlignment = Alignment.Center,
                ) { Icon("movie", null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary) }
                Text(t("No videos found"), style = MaterialTheme.typography.headlineMedium, color = tvP.text, fontWeight = FontWeight.Bold)
                Text(t("Add videos to your phone, then tap Scan again."), color = tvP.textMuted)
                TvActionPill(
                    text = t("Scan again"),
                    icon = "sync",
                    primary = true,
                    modifier = Modifier.focusRequester(topFocusReq),
                    autoScroll = false,
                    onClick = onRefresh,
                )
            }
        }
        return
    }

    val lowRam = LocalLowRam.current
    val heroProg = prefs.progress[hero.uri.toString()]
    val heroIsCont = heroProg != null && heroProg.dur > 0 && heroProg.pos in 3000 until heroProg.dur - 5000

    Box(Modifier.fillMaxSize().background(tvP.bg)) {
        // Full-bleed cinematic Hero artwork backdrop that smoothly crossfades as focus moves!
        Crossfade(
            targetState = hero,
            animationSpec = tween(if (lowRam) 80 else 420, easing = FastOutSlowInEasing),
            label = "tvHeroBg",
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.68f),
        ) { target ->
            val bmp = rememberThumb(target)
            Box(Modifier.fillMaxSize()) {
                if (bmp != null) {
                    Image(
                        bmp,
                        null,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f), tvP.bg),
                            ),
                        ),
                    )
                }
                // Lush cinema scrims fading cleanly left and bottom into the active theme canvas.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.horizontalGradient(
                            0f to tvP.bg,
                            0.38f to tvP.bg.copy(alpha = 0.88f),
                            0.74f to tvP.bg.copy(alpha = 0.28f),
                            1f to Color.Transparent,
                        ),
                    ),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to tvP.bg.copy(alpha = 0.35f),
                            0.55f to Color.Transparent,
                            0.85f to tvP.bg.copy(alpha = 0.84f),
                            1f to tvP.bg,
                        ),
                    ),
                )
            }
        }

        // Scrollable TV hero info + horizontal swimlanes.
        CompositionLocalProvider(LocalBringIntoViewSpec provides heroLockSpec) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 28.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            item(key = "hero") {
                Column(
                    Modifier
                        .fillMaxWidth(0.64f)
                        .padding(start = 36.dp, end = 24.dp, top = 12.dp, bottom = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text(
                                (if (heroIsCont) t("Continue watching") else if (hero.uri.toString() in prefs.favs) t("Favorite") else t("Latest video")).uppercase(),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp,
                            )
                        }
                        if (prefs.profile.name.isNotBlank()) {
                            Text(
                                greeting() + ", ${prefs.profile.name}",
                                color = tvP.textMuted,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Text(
                        hero.name,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = tvP.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (hero.res.isNotBlank()) TvMetaTag(hero.res)
                        if (hero.dur > 0) TvMetaTag(fmt(hero.dur))
                        if (hero.folder.isNotBlank()) TvMetaTag(hero.folder)
                        if (hero.size > 0) TvMetaTag(fmtSize(hero.size))
                    }

                    if (heroIsCont && heroProg != null) {
                        Row(
                            Modifier.fillMaxWidth(0.68f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LinearProgressIndicator(
                                progress = { (heroProg.pos.toFloat() / heroProg.dur).coerceIn(0f, 1f) },
                                modifier = Modifier.weight(1f).height(5.dp).clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = tvP.chipBg,
                                drawStopIndicator = {},
                            )
                            Text(
                                "${fmt(heroProg.pos)} / ${fmt(heroProg.dur)}",
                                color = tvP.textMuted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    androidx.compose.foundation.layout.FlowRow(
                        modifier = Modifier.onFocusChanged {
                            heroBtnsFocused = it.hasFocus
                            if (it.hasFocus) scrollToTop()
                        },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        TvActionPill(
                            text = if (heroIsCont) t("Resume") else t("Play"),
                            icon = "play_arrow",
                            primary = true,
                            modifier = Modifier.focusRequester(topFocusReq),
                            height = 50.dp,
                            autoScroll = false,
                        ) { onPlay(hero, videos) }
                        TvActionPill(
                            text = t("Shuffle"),
                            icon = "shuffle",
                            height = 50.dp,
                            autoScroll = false,
                        ) {
                            val l = videos.shuffled()
                            onPlay(l.first(), l)
                        }
                        TvActionPill(
                            text = t("Scan again"),
                            icon = "sync",
                            height = 50.dp,
                            autoScroll = false,
                            onClick = onRefresh,
                        )
                        Box(
                            Modifier
                                .size(50.dp)
                                .tvFocusRing(CircleShape, focusedColor = tvP.focusBorder, focusedWidth = 2.5.dp)
                                .clip(CircleShape)
                                .background(tvP.chipBg)
                                .tvClickable { openMenu(hero) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon("more_vert", t("More"), Modifier.size(22.dp), tint = tvP.text)
                        }
                    }
                }
            }

            if (cont.isNotEmpty()) {
                item(key = "row_cont") {
                    TvSwimlane(title = t("Continue watching"), icon = "history") {
                        items(cont, key = { "c_${it.id}" }) { v ->
                            TvVideoCard(
                                v = v,
                                prog = prefs.progress[v.uri.toString()],
                                fav = v.uri.toString() in prefs.favs,
                                width = homeCardW + 22.dp,
                                onFocus = { focusedHero = v },
                                onClick = { onPlay(v, cont) },
                                onMenu = { openMenu(v) },
                            )
                        }
                    }
                }
            }

            item(key = "row_recent") {
                TvSwimlane(title = t("Recently added"), icon = "movie") {
                    items(recent, key = { "r_${it.id}" }) { v ->
                        TvVideoCard(
                            v = v,
                            prog = prefs.progress[v.uri.toString()],
                            fav = v.uri.toString() in prefs.favs,
                            width = homeCardW,
                            onFocus = { focusedHero = v },
                            onClick = { onPlay(v, recent) },
                            onMenu = { openMenu(v) },
                        )
                    }
                }
            }

            if (folders.isNotEmpty()) {
                item(key = "row_folders") {
                    TvSwimlane(title = t("Folders"), icon = "folder") {
                        items(folders, key = { "f_${it.first}" }) { (path, count) ->
                            TvFolderTile(
                                name = path.trimEnd('/').substringAfterLast('/').ifBlank { t("Videos") },
                                count = count,
                                width = folderTileW,
                                onClick = { onOpenFolder(path.ifBlank { null }) },
                                onMenu = if (path.isNotBlank()) ({ openFolderMenu(path) }) else null,
                            )
                        }
                    }
                }
            }

            if (favs.isNotEmpty()) {
                item(key = "row_favs") {
                    TvSwimlane(title = t("Your favorites"), icon = "favorite") {
                        items(favs, key = { "fav_${it.id}" }) { v ->
                            TvVideoCard(
                                v = v,
                                prog = prefs.progress[v.uri.toString()],
                                fav = true,
                                width = homeCardW,
                                onFocus = { focusedHero = v },
                                onClick = { onPlay(v, favs) },
                                onMenu = { openMenu(v) },
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
internal fun TvMetaTag(text: String) {
    val tvP = rememberTvPalette()
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tvP.chipBg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, color = tvP.text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TvSwimlane(
    title: String,
    icon: String,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val tvP = rememberTvPalette()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.padding(start = 36.dp, end = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                title,
                color = tvP.text,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            content = content,
        )
    }
}

/** 16:9 widescreen leanback TV card with smooth D-pad focus zoom, glow border, and resume bar. */
@Composable
internal fun TvVideoCard(
    v: Video,
    prog: Prog?,
    fav: Boolean,
    width: Dp? = null,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {},
    onClick: () -> Unit,
    onMenu: () -> Unit = {},
) {
    val bmp = rememberThumb(v)
    val lowRam = LocalLowRam.current
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val registry = LocalTvVideoFocus.current
    val cardReq = remember { FocusRequester() }
    val regKey = remember(v.id) { "${v.id}@${UUID.randomUUID().toString().take(8)}" }
    DisposableEffect(registry, regKey, cardReq) {
        registry?.register(regKey, cardReq)
        onDispose { registry?.unregister(regKey) }
    }
    val longPressMs = remember { ViewConfiguration.getLongPressTimeout().toLong().coerceIn(320L, 420L) }
    var okJob by remember { mutableStateOf<Job?>(null) }
    var okLongFired by remember { mutableStateOf(false) }
    var okPressedDown by remember { mutableStateOf(false) }
    var okDownAt by remember { mutableStateOf(0L) }
    val curOnClick by rememberUpdatedState(onClick)
    val curOnMenu by rememberUpdatedState(onMenu)
    DisposableEffect(Unit) { onDispose { okJob?.cancel() } }

    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.045f else 1f,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.74f, stiffness = 400f),
        label = "tvCardScale",
    )
    val progressFrac = if (prog != null && prog.dur > 0) (prog.pos.toFloat() / prog.dur).coerceIn(0f, 1f) else 0f

    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .focusRequester(cardReq)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged {
                val now = it.isFocused || it.hasFocus
                if (now && !focused) {
                    registry?.lastKey = regKey
                    registry?.lastVideoId = v.id
                    onFocus()
                }
                if (!now) {
                    okJob?.cancel()
                    okJob = null
                    okLongFired = false
                    okPressedDown = false
                    okDownAt = 0L
                }
                focused = now
            }
            .onPreviewKeyEvent { ev ->
                val native = ev.nativeKeyEvent
                when (native.keyCode) {
                    KeyEvent.KEYCODE_MENU -> if (native.action == KeyEvent.ACTION_DOWN && native.repeatCount == 0) {
                        curOnMenu()
                        true
                    } else false
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER -> when (native.action) {
                        KeyEvent.ACTION_DOWN -> {
                            if (native.repeatCount == 0) {
                                okLongFired = false
                                okPressedDown = true
                                okDownAt = native.eventTime
                                okJob?.cancel()
                                okJob = scope.launch {
                                    delay(longPressMs)
                                    if (!okLongFired) {
                                        okLongFired = true
                                        curOnMenu()
                                    }
                                }
                            } else if (!okLongFired && (native.isLongPress || (okDownAt > 0L && native.eventTime - okDownAt >= longPressMs))) {
                                okJob?.cancel()
                                okJob = null
                                okLongFired = true
                                curOnMenu()
                            }
                            true
                        }
                        KeyEvent.ACTION_UP -> {
                            val hadDown = okPressedDown
                            val heldMs = if (okDownAt > 0L) native.eventTime - okDownAt else 0L
                            val wasLong = okLongFired
                            val timedOutLong = hadDown && heldMs >= longPressMs
                            okJob?.cancel()
                            okJob = null
                            okLongFired = false
                            okPressedDown = false
                            okDownAt = 0L
                            if (!native.isCanceled) {
                                when {
                                    wasLong -> Unit
                                    timedOutLong -> curOnMenu()
                                    hadDown -> {
                                        registry?.lastKey = regKey
                                        registry?.lastVideoId = v.id
                                        curOnClick()
                                    }
                                }
                            }
                            true
                        }
                        else -> true
                    }
                    else -> false
                }
            }
            .tvCombinedClickable(
                onClick = {
                    registry?.lastKey = regKey
                    registry?.lastVideoId = v.id
                    onClick()
                },
                onLongClick = onMenu,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF1A1628))
                .tvFocusHalo(
                    focused = focused,
                    shape = RoundedCornerShape(18.dp),
                    accent = accent,
                    idleBorder = tvP.cardBorder,
                    borderWidth = 3.dp,
                ),
        ) {
            if (bmp != null) {
                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon("movie", null, Modifier.size(32.dp), tint = Color.White.copy(alpha = 0.35f))
                }
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.72f)),
                ),
            )
            if (fav) {
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.56f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon("favorite", null, Modifier.size(16.dp), tint = Color(0xFFFF5C8A))
                }
            }
            if (v.dur > 0) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = if (progressFrac > 0.01f) 12.dp else 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(fmt(v.dur), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (progressFrac > 0.01f) {
                LinearProgressIndicator(
                    progress = { progressFrac },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    drawStopIndicator = {},
                )
            }
        }
        Column(Modifier.padding(horizontal = 4.dp)) {
            Text(
                v.name,
                color = if (focused) tvP.text else tvP.text.copy(alpha = 0.9f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(v.res.takeIf { it.isNotBlank() }, v.folder.takeIf { it.isNotBlank() }).joinToString(" · "),
                color = if (focused) tvP.textMuted else tvP.textMuted.copy(alpha = 0.78f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun TvFolderTile(
    name: String,
    count: Int,
    width: Dp = 228.dp,
    modifier: Modifier = Modifier,
    onMenu: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val lowRam = LocalLowRam.current
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val longPressMs = remember { ViewConfiguration.getLongPressTimeout().toLong().coerceIn(320L, 420L) }
    var okJob by remember { mutableStateOf<Job?>(null) }
    var okLongFired by remember { mutableStateOf(false) }
    var okPressedDown by remember { mutableStateOf(false) }
    var okDownAt by remember { mutableStateOf(0L) }
    val curOnClick by rememberUpdatedState(onClick)
    val curOnMenu by rememberUpdatedState(onMenu)
    DisposableEffect(Unit) { onDispose { okJob?.cancel() } }

    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.045f else 1f,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.74f, stiffness = 400f),
        label = "tvFoldScale",
    )
    Row(
        modifier
            .width(width)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged {
                val now = it.isFocused || it.hasFocus
                if (!now) {
                    okJob?.cancel()
                    okJob = null
                    okLongFired = false
                    okPressedDown = false
                    okDownAt = 0L
                }
                focused = now
            }
            .onPreviewKeyEvent { ev ->
                val native = ev.nativeKeyEvent
                val menuCb = curOnMenu
                when (native.keyCode) {
                    KeyEvent.KEYCODE_MENU -> if (menuCb != null && native.action == KeyEvent.ACTION_DOWN && native.repeatCount == 0) {
                        menuCb()
                        true
                    } else false
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER,
                    KeyEvent.KEYCODE_NUMPAD_ENTER -> if (menuCb != null) when (native.action) {
                        KeyEvent.ACTION_DOWN -> {
                            if (native.repeatCount == 0) {
                                okLongFired = false
                                okPressedDown = true
                                okDownAt = native.eventTime
                                okJob?.cancel()
                                okJob = scope.launch {
                                    delay(longPressMs)
                                    if (!okLongFired) {
                                        okLongFired = true
                                        menuCb()
                                    }
                                }
                            } else if (!okLongFired && (native.isLongPress || (okDownAt > 0L && native.eventTime - okDownAt >= longPressMs))) {
                                okJob?.cancel()
                                okJob = null
                                okLongFired = true
                                menuCb()
                            }
                            true
                        }
                        KeyEvent.ACTION_UP -> {
                            val hadDown = okPressedDown
                            val heldMs = if (okDownAt > 0L) native.eventTime - okDownAt else 0L
                            val wasLong = okLongFired
                            val timedOutLong = hadDown && heldMs >= longPressMs
                            okJob?.cancel()
                            okJob = null
                            okLongFired = false
                            okPressedDown = false
                            okDownAt = 0L
                            if (!native.isCanceled) {
                                when {
                                    wasLong -> Unit
                                    timedOutLong -> menuCb()
                                    hadDown -> curOnClick()
                                }
                            }
                            true
                        }
                        else -> true
                    } else false
                    else -> false
                }
            }
            .clip(RoundedCornerShape(20.dp))
            .background(if (focused) tvP.focusBg else tvP.card)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(20.dp),
                accent = accent,
                idleBorder = tvP.cardBorder,
                borderWidth = 2.5.dp,
            )
            .tvCombinedClickable(onClick = onClick, onLongClick = onMenu)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (focused) Color.White.copy(alpha = 0.22f) else accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon("folder", null, Modifier.size(24.dp), tint = if (focused) Color.White else accent)
        }
        Column(Modifier.weight(1f)) {
            Text(
                name,
                color = if (focused) tvP.focusFg else tvP.text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                videoCount(count),
                color = if (focused) tvP.focusFg.copy(alpha = 0.75f) else tvP.textMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
