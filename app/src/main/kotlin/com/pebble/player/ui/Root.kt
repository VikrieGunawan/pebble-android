package com.pebble.player.ui

import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.layout.systemBars
import androidx.lifecycle.Lifecycle
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.delay
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pebble.player.PebbleApp
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Profile
import com.pebble.player.data.Video
import kotlinx.coroutines.launch

@Composable
fun PebbleRoot(app: PebbleApp, openUri: Uri?, onOpenConsumed: () -> Unit) {
    val ctx = LocalContext.current
    val prefs by app.store.prefs.collectAsStateWithLifecycle(Prefs())
    Lang.sel = prefs.lang
    val tvMode = remember(prefs.tvMode) { resolveTvMode(ctx, prefs.tvMode) }
    val lowRam = remember(prefs.lowRamMode) { resolveLowRam(ctx, prefs.lowRamMode) }
    val useDynamic = prefs.dynamic && !tvMode
    LaunchedEffect(lowRam) {
        ThumbCache.configure(lowRam)
        app.media.lowRam = lowRam
    }
    var clearing by remember { mutableStateOf(false) }
    CompositionLocalProvider(
        LocalApp provides app,
        LocalUiStyle provides prefs.uiStyle,
        LocalTvMode provides tvMode,
        LocalLowRam provides lowRam,
    ) {
        val body: @Composable () -> Unit = {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Crossfade(
                    targetState = when {
                        !prefs.loaded -> 0
                        clearing -> 1
                        !prefs.onboarded -> 2
                        else -> 3
                    },
                    animationSpec = tween(if (lowRam) 80 else 300),
                    label = "root",
                ) { s ->
                    when (s) {
                        0 -> Box(Modifier.fillMaxSize().cutoutSides(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(64.dp)) }
                        1 -> Box(Modifier.fillMaxSize().cutoutSides()) { ClearDataScreen(app) { clearing = false } }
                        2 -> Box(Modifier.fillMaxSize().let { m -> if (tvMode) m else m.cutoutSides() }) {
                            if (tvMode) TvOnboarding(prefs, app.store) else Onboarding(prefs, app.store)
                        }
                        else -> MainFlow(app, prefs, openUri, onOpenConsumed) { clearing = true }
                    }
                }
            }
        }
        if (prefs.uiStyle == 1) {
            PebbleMiuixTheme(prefs.theme, useDynamic, Color(prefs.accent), prefs.amoled, body)
        } else {
            PebbleTheme(prefs.theme, useDynamic, Color(prefs.accent), prefs.amoled, body)
        }
    }
}

private fun needPerm() =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE


@Composable
private fun MainFlow(app: PebbleApp, prefs: Prefs, openUri: Uri?, onOpenConsumed: () -> Unit, startClear: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var libFolder by remember { mutableStateOf<String?>(null) }
    var libTrail by remember { mutableStateOf<String?>(null) }
    // scroll positions live here so they survive tab switches (Settings is not kept)
    val homeScroll = rememberScrollState()
    val favGrid = rememberLazyGridState()
    val histGrid = rememberLazyGridState()
    val libGrids = remember { HashMap<String, LazyGridState>() }
    // the folders you opened stay in the location bar (dimmed when you go up), like the website
    val openFolder: (String?) -> Unit = { p -> libFolder = p; if (p != null && libTrail?.startsWith(p) != true) libTrail = p }
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<Video?>(null) }
    var playing by remember { mutableStateOf<Video?>(null) }
    var queue by remember { mutableStateOf<List<Video>>(emptyList()) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, needPerm()) == PackageManager.PERMISSION_GRANTED) }
    var all by remember { mutableStateOf<List<Video>>(emptyList()) }
    var scanned by remember { mutableStateOf(false) }
    var rescan by remember { mutableIntStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    fun refresh() { refreshing = true; rescan++ }
    var folderMenu by remember { mutableStateOf<String?>(null) }
    var profileDialog by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissedVer by remember { mutableStateOf<String?>(null) } // t("Later") hides a version until the app restarts
    var resumeN by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumeN++ }
    // Look for a new release on launch, on every return to the app, and every 5 minutes while it is open (never during playback)
    LaunchedEffect(resumeN) {
        while (true) {
            if (update == null && playing == null) checkUpdateAuto(ctx)?.let { if (it.version != dismissedVer) update = it }
            delay(5 * 60_000L)
        }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }

    LaunchedEffect(granted, rescan) {
        if (granted) {
            val before = all.map { it.id }.toSet()
            if (refreshing) app.media.reindex() // index videos the system scanner hasn't seen yet
            val first = !scanned
            all = app.media.scan(); scanned = true
            if (first && app.media.reindex() > 0) all = app.media.scan()
            if (refreshing) {
                val n = all.count { it.id !in before }
                pebbleToast(ctx, when (n) { 0 -> t("No new videos found"); 1 -> t("1 new video added"); else -> t("{0} new videos added", n) })
            }
        }
        if (refreshing) { delay(700); refreshing = false }
    }
    LaunchedEffect(openUri) {
        if (openUri != null) { playing = app.media.fromUri(openUri); queue = emptyList(); onOpenConsumed() }
    }

    val visible = remember(all, prefs.blacklist, prefs.sort) {
        val l = all.filter { it.path !in prefs.blacklist }
        when (prefs.sort) { 1 -> l.sortedWith { x, y -> NaturalOrder.compare(x.name, y.name) }; 2 -> l.sortedByDescending { it.dur }; 3 -> l.sortedByDescending { it.size }; else -> l }
    }
    fun play(v: Video, list: List<Video>) { playing = v; queue = list }
    // Settings is its own layer: opening it slides the whole page (and the navigation) away once, instead of walking through the tabs.
    var lastTab by remember { mutableIntStateOf(0) }
    LaunchedEffect(tab) { if (tab != 4) lastTab = tab }
    val sp = remember { Animatable(if (tab == 4) 1f else 0f) }
    LaunchedEffect(tab == 4) { sp.animateTo(if (tab == 4) 1f else 0f, tween(380, easing = FastOutSlowInEasing)) }
    val pagerVisible by remember { derivedStateOf { sp.value < 1f } }
    val settingsVisible by remember { derivedStateOf { sp.value > 0f } }
    val isTvRoot = LocalTvMode.current
    BackHandler(!isTvRoot && tab == 4) { tab = lastTab }
    var askExit by remember { mutableStateOf(false) }
    BackHandler(tab == 0 && playing == null) { askExit = true }

    Box(Modifier.fillMaxSize()) {
        val cfg = androidx.compose.ui.platform.LocalConfiguration.current
        val isTv = LocalTvMode.current
        val isLowRam = LocalLowRam.current
        val wide = isTv || (cfg.screenWidthDp >= 744 && cfg.screenHeightDp >= 560) || cfg.screenWidthDp > cfg.screenHeightDp
        val dark = when (prefs.theme) { 1 -> false; 2 -> true; else -> androidx.compose.foundation.isSystemInDarkTheme() }
        // clock, battery and notification icons: dark on light theme, light on dark theme (the player hides the bars itself)
        val barView = androidx.compose.ui.platform.LocalView.current
        LaunchedEffect(dark, playing == null) {
            val win = (barView.context as? android.app.Activity)?.window
            // no grey scrim behind the phone's navigation buttons: they show the app's own bar colour
            if (win != null) win.isNavigationBarContrastEnforced = false
            if (win != null && playing == null) androidx.core.view.WindowCompat.getInsetsController(win, barView).also {
                it.isAppearanceLightStatusBars = !dark
                it.isAppearanceLightNavigationBars = !dark
            }
        }
        CompositionLocalProvider(LocalVideoMenu provides { v: Video -> menuFor = v }, LocalFolderMenu provides { p: String -> folderMenu = p }) {
        if (isTv) {
            TvShell(
                prefs = prefs,
                store = app.store,
                all = all,
                visible = visible,
                tab = tab,
                onTab = { tab = it },
                libFolder = libFolder,
                onOpenFolder = openFolder,
                query = query,
                onQuery = { query = it },
                granted = granted,
                scanned = scanned,
                onRefresh = { refresh() },
                onAskPerm = { ask.launch(needPerm()) },
                onProfile = { profileDialog = true },
                onPlay = ::play,
                onClearAll = startClear,
                favGrid = favGrid,
                histGrid = histGrid,
                libGridFor = { k -> libGrids.getOrPut(k) { LazyGridState() } },
            )
        } else if (prefs.uiStyle == 1) {
            MiuixMainShell(
                prefs = prefs,
                store = app.store,
                all = all,
                visible = visible,
                tab = tab,
                lastTab = lastTab,
                onTab = { tab = it },
                libFolder = libFolder,
                libTrail = libTrail,
                onOpenFolder = openFolder,
                query = query,
                onQuery = { query = it },
                granted = granted,
                scanned = scanned,
                refreshing = refreshing,
                onRefresh = { refresh() },
                onAskPerm = { ask.launch(needPerm()) },
                onToggleTheme = {
                    val nx = (prefs.theme + 1) % 3
                    scope.launch { app.store.put(K.theme, nx) }
                    pebbleToast(ctx, t("Theme") + ": " + listOf(t("Same as device"), t("Light"), t("Dark"))[nx])
                },
                onProfile = { profileDialog = true },
                onPlay = ::play,
                onClearAll = startClear,
                homeScroll = homeScroll,
                favGrid = favGrid,
                histGrid = histGrid,
                wide = wide,
            )
        } else run {
        Row(Modifier.fillMaxSize()) {
        if (wide) PAnim(
            tab != 4,
            enter = slideInHorizontally(tween(380)) { -it } + expandHorizontally(tween(380)),
            exit = slideOutHorizontally(tween(380)) { -it } + shrinkHorizontally(tween(380)),
        ) { PebbleRail(tab) { tab = it } }
        Scaffold(
            // camera notch and side navigation buttons: the whole page (header included) stays clear of them; the start side is left to the rail while it is shown
            modifier = Modifier.weight(1f).let { m ->
                val sides = if (wide && tab != 4) WindowInsetsSides.End else WindowInsetsSides.Horizontal
                m.windowInsetsPadding(WindowInsets.navigationBars.only(sides)).windowInsetsPadding(WindowInsets.displayCutout.only(sides))
            },
            contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Vertical),
            topBar = {
                PebbleTopBar(
                    showLogo = !wide, query = query, onQuery = { query = it; if (it.isNotEmpty() && tab != 1 && tab != 4) tab = 1 },
                    placeholder = if (tab == 4) t("Search settings") else t("Search your videos"),
                    settingsOn = tab == 4, onSettings = { tab = if (tab == 4) lastTab else 4 },
                    themeMode = prefs.theme,
                    onToggleTheme = {
                        val nx = (prefs.theme + 1) % 3
                        scope.launch { app.store.put(K.theme, nx) }
                        pebbleToast(ctx, t("Theme") + ": " + listOf(t("Same as device"), t("Light"), t("Dark"))[nx])
                    },
                    profile = prefs.profile, onProfile = { profileDialog = true },
                )
            },
            bottomBar = {
                if (!wide) PAnim(
                    tab != 4,
                    enter = slideInHorizontally(tween(380)) { -it } + expandVertically(tween(380)),
                    exit = slideOutHorizontally(tween(380)) { -it } + shrinkVertically(tween(380)),
                ) { PebbleTabBar(tab) { tab = it } }
            },
        ) { pad ->
            val focus = androidx.compose.ui.platform.LocalFocusManager.current
            Box(Modifier.padding(pad).fillMaxSize().clipToBounds().pointerInput(Unit) { detectTapGestures { focus.clearFocus() } }) {
                if (pagerVisible) Box(Modifier.fillMaxSize().graphicsLayer { translationX = -sp.value * size.width }) {
                    // Tabs sit side by side; switching slides the strip and the tabs in between pass by.
                    TabPager(
                        tab = if (tab == 4) lastTab else tab, count = 4, onTab = { tab = it }, active = tab != 4, fade = prefs.tabAnim == 0 || isLowRam,
                        inFolder = tab == 1 && !libFolder.isNullOrBlank(),
                        onFolderUp = {
                            val segs = libFolder?.split('/')?.filter { it.isNotBlank() } ?: emptyList()
                            openFolder(if (segs.size <= 1) null else segs.dropLast(1).joinToString("/") + "/")
                        },
                    ) { t ->
                        if (!granted) {
                            PermissionPrompt { ask.launch(needPerm()) }
                        } else if (!scanned) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator(Modifier.size(56.dp)) }
                        } else {
                            val tabBody: @Composable () -> Unit = {
                                when (t) {
                                    0 -> HomeTab(prefs, visible, { refresh() }, ::play, { tab = it }, openFolder, homeScroll)
                                    1 -> LibraryTab(prefs, app.store, visible, libFolder, libTrail, openFolder, query, ::play) { k -> libGrids.getOrPut(k) { LazyGridState() } }
                                    2 -> FavoritesTab(prefs, app.store, visible.filter { it.uri.toString() in prefs.favs }, ::play, favGrid)
                                    else -> {
                                        val l = visible.filter { it.uri.toString() in prefs.progress }.sortedByDescending { prefs.progress[it.uri.toString()]?.ts ?: 0L }
                                        HistoryTab(prefs, app.store, l, ::play, histGrid)
                                    }
                                }
                            }
                            if (isTv) Box(Modifier.fillMaxSize().tvOverscanSafe()) { tabBody() }
                            else PullPage(refreshing, { refresh() }, tabBody)
                        }
                    }
                }
                if (settingsVisible) Box(Modifier.fillMaxSize().graphicsLayer { translationX = (1f - sp.value) * size.width }) {
                    SettingsScreen(prefs, app.store, all, { refresh() }, startClear, query)
                    // the same indicator as Home's pull-to-refresh: it slides in, spins, then slides away
                    val pst = rememberPullToRefreshState()
                    LaunchedEffect(refreshing) { if (refreshing) pst.animateToThreshold() else pst.animateToHidden() }
                    Box(Modifier.align(Alignment.TopCenter).statusBarsPadding()) {
                        PullToRefreshDefaults.LoadingIndicator(state = pst, isRefreshing = refreshing)
                    }
                }
            }
        }
        }
        }
        }
        folderMenu?.let { p ->
            FolderMenuSheet(p, visible, prefs, app.store, onPlay = ::play, onOpen = { openFolder(p); tab = 1 }, onDismiss = { folderMenu = null })
        }
        menuFor?.let { v ->
            VideoMenuSheet(v, prefs, app.store, onPlay = { play(v, visible) }, onRescan = { rescan++ }, onDismiss = { menuFor = null })
        }
        playing?.let { v ->
            PredictiveBack(true, { playing = null }) {
                PlayerScreen(v, queue, prefs, app.store, { playing = null }, { playing = it })
            }
        }
    }

    update?.let { u -> UpdateDialog(u, { dismissedVer = u.version; update = null }, { skipVersion(ctx, u.version); update = null }) }
    if (askExit) {
        if (prefs.uiStyle == 1) MiuixExitDialog(onStay = { askExit = false }, onExit = { askExit = false; (ctx as? android.app.Activity)?.finish() })
        else AlertDialog(
            onDismissRequest = { askExit = false }, title = { Text(t("Exit Pebble?")) }, text = { Text(t("Do you want to close the app?")) },
            confirmButton = { TextButton({ askExit = false; (ctx as? android.app.Activity)?.finish() }) { Text(t("Exit")) } },
            dismissButton = { TextButton({ askExit = false }) { Text(t("Stay")) } },
        )
    }
    if (profileDialog) {
        if (isTvRoot) TvProfileDialog(prefs.profile, { profileDialog = false }) { p -> scope.launch { app.store.saveProfile(p) }; profileDialog = false }
        else if (prefs.uiStyle == 1) MiuixProfileDialog(prefs.profile, { profileDialog = false }) { p -> scope.launch { app.store.saveProfile(p) }; profileDialog = false }
        else ProfileDialog(prefs.profile, { profileDialog = false }) { p -> scope.launch { app.store.saveProfile(p) }; profileDialog = false }
    }
}

/** Pull down to rescan, with the Material 3 Expressive loading indicator (the same one used for buffering). */
@Composable
private fun PullPage(refreshing: Boolean, onRefresh: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = refreshing, onRefresh = onRefresh, state = state, modifier = Modifier.fillMaxSize(),
        indicator = { PullToRefreshDefaults.LoadingIndicator(state = state, isRefreshing = refreshing, modifier = Modifier.align(Alignment.TopCenter)) },
    ) { content() }
}

/** Keeps the UI away from a camera notch on the left or right edge (landscape). */
@Composable
private fun Modifier.cutoutSides(): Modifier = windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))

@Composable
private fun PermissionPrompt(onAsk: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        AppMark(96)
        Spacer(Modifier.height(24.dp))
        Text(t("Let Pebble find your videos"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(t("Pebble only reads video files on this device. Nothing is uploaded."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAsk, shapes = ButtonDefaults.shapes(), modifier = Modifier.height(52.dp)) { Text(t("Allow access")) }
    }
}

/** Profile editor. Portrait: one scrolling column. Landscape: photo and name on the left, emoji and colors on the right. */
@Composable
private fun ProfileDialog(p: Profile, onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    var cur by remember { mutableStateOf(p) }
    val cs = MaterialTheme.colorScheme
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
            val land = maxWidth > maxHeight
            @Composable
            fun hero(avatar: Dp) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cs.surfaceContainer).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PhotoAvatar(cur, avatar) { cur = cur.copy(photo = it, emoji = "") }
                    Text(t("Tap the photo to change it"), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    OutlinedTextField(cur.name, { cur = cur.copy(name = it.take(24)) }, label = { Text(t("Name")) }, singleLine = true, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth())
                    if (cur.photo.isNotEmpty()) Row(
                        Modifier.clip(RoundedCornerShape(50)).background(cs.surfaceContainerHighest).clickable { cur = cur.copy(photo = "") }.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon("close", null, Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                        Text(t("Remove photo"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
            @Composable
            fun actions() {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.height(44.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainerHighest).clickable(onClick = onDismiss).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text(t("Cancel"), fontWeight = FontWeight.ExtraBold)
                    }
                    Row(
                        Modifier.height(44.dp).clip(RoundedCornerShape(16.dp)).background(cs.primary).clickable { onSave(cur) }.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon("check", null, Modifier.size(20.dp), tint = cs.onPrimary)
                        Text(t("Save"), color = cs.onPrimary, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Column(
                Modifier.widthIn(max = if (land) 780.dp else 460.dp).fillMaxWidth().heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(32.dp)).background(cs.surfaceContainerHigh),
            ) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Your profile"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (land) actions()
                }
                if (land) Row(Modifier.weight(1f, fill = false).padding(horizontal = 16.dp).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(Modifier.width(230.dp).verticalScroll(rememberScrollState())) { hero(72.dp) }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { EmojiColorPicker(cur, compact = true) { cur = it } }
                } else {
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        hero(108.dp)
                        EmojiColorPicker(cur) { cur = it }
                    }
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) { actions() }
                }
            }
        }
    }
}
