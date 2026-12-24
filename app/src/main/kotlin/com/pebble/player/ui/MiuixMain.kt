package com.pebble.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator as MiuixLoading
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgress
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavBarItem
import top.yukonga.miuix.kmp.basic.NavigationRail as MiuixNavRail
import top.yukonga.miuix.kmp.basic.NavigationRailItem as MiuixNavRailItem
import top.yukonga.miuix.kmp.basic.PullToRefresh as MiuixPullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as MiuixSmallTopBar
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState as rememberMiuixPullState
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog as MiuixWindowDialog

private fun fmtLongMiuix(ms: Long): String {
    val m = ms / 60000
    val h = m / 60
    return if (h > 0) t("{0}h {1}m", h, m % 60) else t("{0}m", m)
}

@Composable
private fun miuixGridColumns(prefs: Prefs): GridCells = when {
    prefs.layout == 1 -> GridCells.Fixed(1)
    LocalTvMode.current -> GridCells.Adaptive(tvCardMinWidth(prefs))
    isPhoneScreen() -> GridCells.Fixed(phoneCols(prefs))
    else -> GridCells.Adaptive(when (prefs.gridSize) { 0 -> 150.dp; 2 -> 240.dp; else -> 190.dp })
}

@Composable
internal fun MiuixMainShell(
    prefs: Prefs,
    store: Store,
    all: List<Video>,
    visible: List<Video>,
    tab: Int,
    lastTab: Int,
    onTab: (Int) -> Unit,
    libFolder: String?,
    libTrail: String? = null,
    onOpenFolder: (String?) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    granted: Boolean,
    scanned: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onAskPerm: () -> Unit,
    onToggleTheme: () -> Unit,
    onProfile: () -> Unit,
    onPlay: (Video, List<Video>) -> Unit,
    onClearAll: () -> Unit,
    homeScroll: ScrollState,
    favGrid: LazyGridState,
    histGrid: LazyGridState,
    wide: Boolean,
) {
    val mc = MiuixTheme.colorScheme
    val scrollBehavior = MiuixScrollBehavior()
    val titles = listOf(t("Home"), t("Library"), t("Favorites"), t("History"), t("Settings"))
    val themeIcon = listOf("contrast", "light_mode", "dark_mode")[prefs.theme.coerceIn(0, 2)]

    Row(Modifier.fillMaxSize().background(mc.background)) {
        if (wide && tab != 4) {
            MiuixNavRail(
                header = {
                    Column(
                        Modifier.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StaticMark(38.dp)
                        MiuixText("Pebble", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    }
                },
            ) {
                MiuixNavRailItem(selected = tab == 0, onClick = { onTab(0) }, icon = Icons.Rounded.Home, label = t("Home"))
                MiuixNavRailItem(selected = tab == 1, onClick = { onTab(1) }, icon = Icons.Rounded.VideoLibrary, label = t("Library"))
                MiuixNavRailItem(selected = tab == 2, onClick = { onTab(2) }, icon = Icons.Rounded.Favorite, label = t("Favorites"))
                MiuixNavRailItem(selected = tab == 3, onClick = { onTab(3) }, icon = Icons.Rounded.History, label = t("History"))
            }
        }

        MiuixScaffold(
            modifier = Modifier.weight(1f).let { m ->
                val sides = if (wide && tab != 4) WindowInsetsSides.End else WindowInsetsSides.Horizontal
                m.windowInsetsPadding(WindowInsets.navigationBars.only(sides)).windowInsetsPadding(WindowInsets.displayCutout.only(sides))
            },
            topBar = {
                if (tab != 4) {
                    Column(Modifier.background(mc.surface)) {
                        MiuixSmallTopBar(
                            title = if (tab == 0) "Pebble" else titles[tab.coerceIn(0, 4)],
                            scrollBehavior = scrollBehavior,
                            actions = {
                                MiuixIconButton(onClick = onToggleTheme) {
                                    Icon(themeIcon, t("Theme"), Modifier.size(22.dp), tint = mc.onSurface, fill = true)
                                }
                                MiuixIconButton(onClick = { onTab(if (tab == 4) lastTab else 4) }) {
                                    Icon("settings", t("Settings"), Modifier.size(22.dp), tint = if (tab == 4) mc.primary else mc.onSurface, fill = true)
                                }
                                Box(Modifier.padding(end = 10.dp).clickable(onClick = onProfile)) {
                                    Avatar(prefs.profile, 32.dp)
                                }
                            },
                        )
                        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                            MiuixTextField(
                                value = query,
                                onValueChange = { onQuery(it); if (it.isNotEmpty() && tab != 1 && tab != 4) onTab(1) },
                                label = t("Search your videos"),
                                singleLine = true,
                                leadingIcon = {
                                    Icon("search", null, Modifier.padding(start = 12.dp).size(18.dp), tint = mc.onSurfaceVariantActions, fill = true)
                                },
                                trailingIcon = if (query.isNotEmpty()) {
                                    {
                                        MiuixIconButton(onClick = { onQuery("") }) {
                                            Icon("close", t("Clear"), Modifier.size(16.dp), tint = mc.onSurfaceVariantActions, fill = true)
                                        }
                                    }
                                } else null,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!wide && tab != 4) {
                    MiuixNavBar {
                        MiuixNavBarItem(selected = tab == 0, onClick = { onTab(0) }, icon = Icons.Rounded.Home, label = t("Home"))
                        MiuixNavBarItem(selected = tab == 1, onClick = { onTab(1) }, icon = Icons.Rounded.VideoLibrary, label = t("Library"))
                        MiuixNavBarItem(selected = tab == 2, onClick = { onTab(2) }, icon = Icons.Rounded.Favorite, label = t("Favorites"))
                        MiuixNavBarItem(selected = tab == 3, onClick = { onTab(3) }, icon = Icons.Rounded.History, label = t("History"))
                    }
                }
            },
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).background(mc.background)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "miuixTab",
                ) { curTab ->
                    when {
                        curTab == 4 -> MiuixSettingsScreen(
                            prefs = prefs,
                            store = store,
                            all = all,
                            onRescan = onRefresh,
                            onClearAll = onClearAll,
                            query = query,
                            onQueryChange = onQuery,
                            onBack = { onTab(lastTab) },
                        )
                        !granted -> MiuixPermissionPrompt(onAskPerm)
                        !scanned -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { MiuixLoading() }
                        else -> {
                            val isTv = LocalTvMode.current
                            val tabBody: @Composable () -> Unit = {
                                when (curTab) {
                                    0 -> MiuixHomeTab(prefs, visible, onRefresh, onPlay, onTab, onOpenFolder, homeScroll)
                                    1 -> MiuixLibraryTab(prefs, store, visible, libFolder, libTrail, onOpenFolder, query, onPlay)
                                    2 -> MiuixFavoritesTab(prefs, store, visible.filter { it.uri.toString() in prefs.favs }, favGrid, onPlay)
                                    else -> MiuixHistoryTab(
                                        prefs = prefs,
                                        store = store,
                                        videos = visible.filter { it.uri.toString() in prefs.progress }.sortedByDescending { prefs.progress[it.uri.toString()]?.ts ?: 0L },
                                        state = histGrid,
                                        onPlay = onPlay,
                                    )
                                }
                            }
                            if (isTv) {
                                Box(Modifier.fillMaxSize().tvOverscanSafe()) { tabBody() }
                            } else {
                                val pullState = rememberMiuixPullState()
                                MiuixPullToRefresh(
                                    isRefreshing = refreshing,
                                    onRefresh = onRefresh,
                                    pullToRefreshState = pullState,
                                    content = tabBody,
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
private fun MiuixPermissionPrompt(onAsk: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        MiuixCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StaticMark(72.dp)
                MiuixText(t("Let Pebble find your videos"), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = mc.onSurface)
                MiuixText(t("Pebble only reads video files on this device. Nothing is uploaded."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                MiuixButton(
                    onClick = onAsk,
                    colors = MiuixButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    MiuixText(t("Allow access"), color = mc.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MiuixStatPill(icon: String, text: String) {
    val mc = MiuixTheme.colorScheme
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(mc.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = mc.primary, fill = true)
        MiuixText(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mc.onSurface)
    }
}

@Composable
private fun MiuixHomeTab(
    prefs: Prefs,
    videos: List<Video>,
    onRefresh: () -> Unit,
    onPlay: (Video, List<Video>) -> Unit,
    openTab: (Int) -> Unit,
    openFolder: (String?) -> Unit,
    scroll: ScrollState,
) {
    val mc = MiuixTheme.colorScheme
    val cont = videos.filter { v -> prefs.progress[v.uri.toString()]?.let { it.dur > 0 && it.pos in 3000 until it.dur - 5000 } == true }
        .sortedByDescending { prefs.progress[it.uri.toString()]?.ts ?: 0L }
    val recent = videos.sortedByDescending { it.added }.take(12)
    val favs = videos.filter { it.uri.toString() in prefs.favs }
    val folders = videos.groupingBy { it.path }.eachCount().entries.sortedByDescending { it.value }.take(10)
    val hero = cont.firstOrNull() ?: recent.firstOrNull()

    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiuixText(
                (greeting() + if (prefs.profile.name.isNotBlank()) ", ${prefs.profile.name}" else "").uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = mc.primary,
                letterSpacing = 1.sp,
            )
            MiuixText(t("What are we watching today?"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = mc.onSurface)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiuixCard(Modifier.weight(1f), onClick = { if (videos.isNotEmpty()) { val l = videos.shuffled(); onPlay(l.first(), l) } }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiuixFilledBadge("shuffle", mc.primary, 36)
                    MiuixText(t("Shuffle all"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    MiuixText(t("Random mix"), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                }
            }
            MiuixCard(Modifier.weight(1f), onClick = onRefresh) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiuixFilledBadge("sync", mc.primary, 36)
                    MiuixText(t("Scan again"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    MiuixText(t("Find new videos"), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiuixCard(Modifier.weight(1f), onClick = { openTab(2) }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiuixFilledBadge("favorite", Color(0xFFE84A5F), 36)
                    MiuixText(t("Favorites"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    MiuixText(t("{0} pinned", favs.size), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                }
            }
            MiuixCard(Modifier.weight(1f), onClick = { openTab(3) }) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiuixFilledBadge("history", Color(0xFF18A979), 36)
                    MiuixText(t("History"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    MiuixText(t("Pick up again"), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                }
            }
        }

        if (hero == null) {
            MiuixCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon("movie", null, Modifier.size(30.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                    MiuixText(t("No videos found"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    MiuixText(t("Add videos to your phone, then tap Scan again."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                }
            }
            return@Column
        }

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiuixStatPill("video_library", videoCount(videos.size))
            MiuixStatPill("schedule", fmtLongMiuix(videos.sumOf { it.dur }))
            MiuixStatPill("folder", t("{0} folders", folders.size))
        }

        val heroBmp = rememberThumb(hero)
        val heroProg = prefs.progress[hero.uri.toString()]
        MiuixCard(Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(20.dp)), cornerRadius = 20.dp, onClick = { onPlay(hero, videos) }) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color(0xFF141418))) {
                heroBmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000)))))
                Column(Modifier.align(Alignment.BottomStart).padding(16.dp).fillMaxWidth(0.76f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MiuixText(if (cont.isNotEmpty()) t("Continue watching") else t("Latest video"), fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold)
                    MiuixText(hero.name, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (heroProg != null && heroProg.dur > 0) {
                        MiuixText("${fmt(heroProg.pos)} / ${fmt(heroProg.dur)}", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                        MiuixLinearProgress(progress = (heroProg.pos.toFloat() / heroProg.dur).coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth())
                    }
                }
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(14.dp).size(48.dp).clip(CircleShape).background(mc.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon("play_arrow", t("Play"), Modifier.size(28.dp), tint = mc.onPrimary, fill = true)
                }
            }
        }

        if (cont.size > 1) {
            MiuixSmallTitle(t("Continue watching").uppercase())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                items(cont.drop(1), key = { it.id }) { v -> MiuixVideoCard(v, prefs, Modifier.width(200.dp)) { onPlay(v, cont) } }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            MiuixSmallTitle(t("Recently added").uppercase(), Modifier.weight(1f))
            MiuixTextButton(text = t("See all"), onClick = { openFolder(null); openTab(1) })
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
            items(recent, key = { it.id }) { v -> MiuixVideoCard(v, prefs, Modifier.width(200.dp)) { onPlay(v, recent) } }
        }

        if (folders.size > 1) {
            MiuixSmallTitle(t("Folders").uppercase())
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(folders, key = { it.key }) { e ->
                    MiuixCard(Modifier.width(150.dp), onClick = { openFolder(e.key.ifBlank { null }); openTab(1) }) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiuixFilledBadge("folder", mc.primary, 36)
                            MiuixText(e.key.trimEnd('/').substringAfterLast('/').ifBlank { t("Videos") }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = mc.onSurface)
                            MiuixText(videoCount(e.value), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                        }
                    }
                }
            }
        }

        if (favs.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MiuixSmallTitle(t("Your favorites").uppercase(), Modifier.weight(1f))
                MiuixTextButton(text = t("See all"), onClick = { openTab(2) })
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(favs.take(12), key = { it.id }) { v -> MiuixVideoCard(v, prefs, Modifier.width(200.dp)) { onPlay(v, favs) } }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MiuixLibraryTab(
    prefs: Prefs,
    store: Store,
    videos: List<Video>,
    folder: String?,
    trail: String?,
    onFolder: (String?) -> Unit,
    query: String,
    onPlay: (Video, List<Video>) -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var sortMenu by remember { mutableStateOf(false) }
    val sorts = listOf(t("Recently added"), t("Name"), t("Duration"), t("File size"))
    val base = folder?.split('/')?.filter { it.isNotBlank() } ?: emptyList()
    val trailSegs = trail?.split('/')?.filter { it.isNotBlank() } ?: base
    val shown = videos.filter { v ->
        if (query.isNotBlank()) v.name.contains(query, true)
        else {
            val s = v.path.split('/').filter { it.isNotBlank() }
            s.size >= base.size && s.subList(0, base.size) == base
        }
    }
    val subFolders = if (query.isNotBlank()) emptyList() else videos.mapNotNull { v ->
        val s = v.path.split('/').filter { it.isNotBlank() }
        if (s.size > base.size && s.subList(0, base.size) == base) s.subList(0, base.size + 1).joinToString("/") + "/" else null
    }.groupingBy { it }.eachCount().entries.sortedWith { x, y ->
        NaturalOrder.compare(x.key.trimEnd('/').substringAfterLast('/'), y.key.trimEnd('/').substringAfterLast('/'))
    }
    val directVideos = if (query.isNotBlank()) shown else shown.filter { v ->
        v.path.split('/').filter { it.isNotBlank() }.size == base.size
    }
    val cols = miuixGridColumns(prefs)

    LazyVerticalGrid(
        columns = cols,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MiuixText(
                    videoCount(shown.size) + " · ${fmtLongMiuix(shown.sumOf { it.dur })} · ${fmtSize(shown.sumOf { it.size })}",
                    fontSize = 12.sp,
                    color = mc.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiuixCard(Modifier.weight(1f), onClick = { sortMenu = true }) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon("sort", null, Modifier.size(18.dp), tint = mc.primary, fill = true)
                            MiuixText(sorts.getOrElse(prefs.sort) { sorts[1] }, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = mc.onSurface, maxLines = 1)
                            Spacer(Modifier.weight(1f))
                            Icon("expand_more", null, Modifier.size(18.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                        }
                    }
                    MiuixIconButton(onClick = { scope.launch { store.put(K.layout, if (prefs.layout == 0) 1 else 0) } }) {
                        Icon(if (prefs.layout == 0) "view_list" else "grid_view", t("Layout"), Modifier.size(22.dp), tint = mc.onSurface, fill = true)
                    }
                }
                if (trailSegs.isNotEmpty() && query.isBlank()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiuixTextButton(text = t("All"), onClick = { onFolder(null) })
                        trailSegs.forEachIndexed { idx, seg ->
                            val p = trailSegs.take(idx + 1).joinToString("/") + "/"
                            val dimmed = idx >= base.size
                            MiuixText("/", color = mc.onSurfaceVariantSummary, modifier = Modifier.alpha(if (dimmed) 0.45f else 1f))
                            MiuixTextButton(
                                text = seg,
                                onClick = { onFolder(p) },
                                modifier = Modifier.alpha(if (dimmed) 0.5f else 1f),
                            )
                        }
                    }
                }
            }
        }
        if (subFolders.isEmpty() && directVideos.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MiuixCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon("video_library", null, Modifier.size(30.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                        MiuixText(if (query.isBlank()) t("No videos here") else t("No results"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                        MiuixText(
                            if (query.isBlank()) t("Check Settings → Library for hidden folders.") else t("Try another word."),
                            fontSize = 13.sp,
                            color = mc.onSurfaceVariantSummary,
                        )
                    }
                }
            }
        }
        items(subFolders, key = { "f_${it.key}" }) { e ->
            val menu = LocalFolderMenu.current
            MiuixCard(Modifier.fillMaxWidth(), onClick = { onFolder(e.key) }) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiuixFilledBadge("folder", mc.primary, 36)
                    Column(Modifier.weight(1f)) {
                        MiuixText(e.key.trimEnd('/').substringAfterLast('/'), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = mc.onSurface)
                        MiuixText(videoCount(e.value), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                    }
                    MiuixIconButton(onClick = { menu(e.key) }) {
                        Icon("more_vert", t("More"), Modifier.size(20.dp), tint = mc.onSurfaceVariantActions, fill = true)
                    }
                }
            }
        }
        items(directVideos, key = { "v_${it.id}" }) { v ->
            if (prefs.layout == 1) MiuixVideoRow(v, prefs) { onPlay(v, shown) }
            else MiuixVideoCard(v, prefs, Modifier.fillMaxWidth()) { onPlay(v, shown) }
        }
    }

    if (sortMenu) {
        MiuixSortSheet(prefs.sort, onPick = { scope.launch { store.put(K.sort, it) } }, onDismiss = { sortMenu = false })
    }
}

@Composable
private fun MiuixFavoritesTab(
    prefs: Prefs,
    store: Store,
    videos: List<Video>,
    state: LazyGridState,
    onPlay: (Video, List<Video>) -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    val cols = miuixGridColumns(prefs)

    if (videos.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            MiuixCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon("favorite", null, Modifier.size(30.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                    MiuixText(t("No favorites yet"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    MiuixText(t("Open a video menu and tap Favorite to pin it here."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                }
            }
        }
        return
    }
    LazyVerticalGrid(
        state = state,
        columns = cols,
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    MiuixSmallTitle("${t("Favorites").uppercase()} · ${videos.size}", Modifier.weight(1f))
                    MiuixIconButton(onClick = { scope.launch { store.put(K.layout, if (prefs.layout == 0) 1 else 0) } }) {
                        Icon(if (prefs.layout == 0) "view_list" else "grid_view", t("Layout"), Modifier.size(20.dp), tint = mc.onSurface, fill = true)
                    }
                    MiuixIconButton(onClick = { confirm = true }) {
                        Icon("delete_sweep", t("Clear all"), Modifier.size(20.dp), tint = mc.onSurfaceVariantActions, fill = true)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiuixButton(
                        onClick = { val l = videos.shuffled(); onPlay(l.first(), l) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon("shuffle", null, Modifier.size(16.dp), tint = mc.onSurface, fill = true)
                        Spacer(Modifier.width(6.dp))
                        MiuixText(t("Shuffle"), color = mc.onSurface, fontSize = 13.sp)
                    }
                    MiuixButton(
                        onClick = { onPlay(videos.first(), videos) },
                        colors = MiuixButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon("play_arrow", null, Modifier.size(16.dp), tint = mc.onPrimary, fill = true)
                        Spacer(Modifier.width(6.dp))
                        MiuixText(t("Play all"), color = mc.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        items(videos, key = { it.id }) { v ->
            if (prefs.layout == 1) MiuixVideoRow(v, prefs) { onPlay(v, videos) }
            else MiuixVideoCard(v, prefs, Modifier.fillMaxWidth()) { onPlay(v, videos) }
        }
    }
    if (confirm) {
        MiuixWindowDialog(
            show = true,
            title = t("Clear all favorites?"),
            summary = t("Your videos stay on the phone. Only the pins are removed."),
            onDismissRequest = { confirm = false },
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixTextButton(text = t("Cancel"), onClick = { confirm = false }, modifier = Modifier.weight(1f))
                MiuixTextButton(
                    text = t("Clear"),
                    onClick = { confirm = false; scope.launch { store.clearFavs() } },
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MiuixHistoryTab(
    prefs: Prefs,
    store: Store,
    videos: List<Video>,
    state: LazyGridState,
    onPlay: (Video, List<Video>) -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    val cols = miuixGridColumns(prefs)

    if (videos.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            MiuixCard(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon("history", null, Modifier.size(30.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                    MiuixText(t("Nothing here yet"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                    MiuixText(t("Start a video and it will appear in your history."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                }
            }
        }
        return
    }
    LazyVerticalGrid(
        state = state,
        columns = cols,
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MiuixSmallTitle("${t("History").uppercase()} · ${videos.size}", Modifier.weight(1f))
                MiuixIconButton(onClick = { scope.launch { store.put(K.layout, if (prefs.layout == 0) 1 else 0) } }) {
                    Icon(if (prefs.layout == 0) "view_list" else "grid_view", t("Layout"), Modifier.size(20.dp), tint = mc.onSurface, fill = true)
                }
                MiuixIconButton(onClick = { confirm = true }) {
                    Icon("delete_sweep", t("Clear history"), Modifier.size(20.dp), tint = mc.onSurfaceVariantActions, fill = true)
                }
            }
        }
        items(videos, key = { it.id }) { v ->
            if (prefs.layout == 1) MiuixVideoRow(v, prefs) { onPlay(v, videos) }
            else MiuixVideoCard(v, prefs, Modifier.fillMaxWidth()) { onPlay(v, videos) }
        }
    }
    if (confirm) {
        MiuixWindowDialog(
            show = true,
            title = t("Clear history?"),
            summary = t("Resume positions will be removed."),
            onDismissRequest = { confirm = false },
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixTextButton(text = t("Cancel"), onClick = { confirm = false }, modifier = Modifier.weight(1f))
                MiuixTextButton(
                    text = t("Clear"),
                    onClick = { confirm = false; scope.launch { store.clearHistory() } },
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MiuixVideoCard(v: Video, prefs: Prefs, modifier: Modifier, onClick: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    val menu = LocalVideoMenu.current
    val bmp = rememberThumb(v)
    val pr = prefs.progress[v.uri.toString()]
    val f = if (pr != null && pr.dur > 0) (pr.pos.toFloat() / pr.dur).coerceIn(0f, 1f) else 0f
    MiuixCard(modifier.tvFocusRing(RoundedCornerShape(16.dp)), cornerRadius = 16.dp, onClick = onClick) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color(0xFF141418))) {
                bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                if (bmp == null) Icon("movie", null, Modifier.align(Alignment.Center).size(26.dp), tint = Color.White.copy(alpha = 0.6f), fill = true)
                MiuixText(
                    fmt(v.dur),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xAA000000)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
                if (f > 0.01f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color(0x44FFFFFF))) {
                    Box(Modifier.fillMaxWidth(f).height(3.dp).background(mc.primary))
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    MiuixText(v.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = mc.onSurface)
                    MiuixText(listOfNotNull(v.res.takeIf { it.isNotEmpty() }, fmtSize(v.size)).joinToString(" · "), fontSize = 11.sp, color = mc.onSurfaceVariantSummary, maxLines = 1)
                }
                MiuixIconButton(onClick = { menu(v) }) {
                    Icon("more_vert", t("More"), Modifier.size(18.dp), tint = mc.onSurfaceVariantActions, fill = true)
                }
            }
        }
    }
}

@Composable
private fun MiuixVideoRow(v: Video, prefs: Prefs, onClick: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    val menu = LocalVideoMenu.current
    val bmp = rememberThumb(v)
    val pr = prefs.progress[v.uri.toString()]
    val f = if (pr != null && pr.dur > 0) (pr.pos.toFloat() / pr.dur).coerceIn(0f, 1f) else 0f
    MiuixCard(Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(16.dp)), cornerRadius = 16.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(104.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Color(0xFF141418))) {
                bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                if (bmp == null) Icon("movie", null, Modifier.align(Alignment.Center).size(22.dp), tint = Color.White.copy(alpha = 0.6f), fill = true)
                MiuixText(
                    fmt(v.dur),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xAA000000)).padding(horizontal = 5.dp, vertical = 1.dp),
                )
                if (f > 0.01f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color(0x44FFFFFF))) {
                    Box(Modifier.fillMaxWidth(f).height(3.dp).background(mc.primary))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MiuixText(v.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, color = mc.onSurface)
                MiuixText(listOfNotNull(v.res.takeIf { it.isNotEmpty() }, fmtSize(v.size)).joinToString(" · "), fontSize = 12.sp, color = mc.onSurfaceVariantSummary, maxLines = 1)
            }
            MiuixIconButton(onClick = { menu(v) }) {
                Icon("more_vert", t("More"), Modifier.size(20.dp), tint = mc.onSurfaceVariantActions, fill = true)
            }
        }
    }
}
