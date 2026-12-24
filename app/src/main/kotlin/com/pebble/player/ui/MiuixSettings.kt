package com.pebble.player.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.Settings
import android.view.Display
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixDivider
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgress
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.SliderPreference as MiuixSliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as MiuixSwitchPreference
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference as MiuixDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.roundToInt

private const val PEBBLE_REPO = "https://github.com/VikrieGunawan/pebble-android"
private val VOL_PRESETS = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
private val BRI_PRESETS = listOf(0.15f, 0.4f, 0.7f, 1f)

private data class MiuixCat(
    val id: String,
    val icon: String,
    val tint: Color,
    val title: String,
    val sub: String,
)

@Composable
private fun MiuixUiStyleCard(current: Int, onPick: (Int) -> Unit) {
    val mc = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    MiuixCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiuixFilledBadge("tune", mc.primary, 36)
                Column(Modifier.weight(1f)) {
                    MiuixText(t("UI Style"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = mc.onSurface)
                    MiuixText(
                        if (current == 1) "MIUIX · HyperOS (Experimental)" else "Material 3 Expressive",
                        fontSize = 12.sp,
                        color = mc.onSurfaceVariantSummary,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple(0, "palette", "Material 3"), Triple(1, "view_comfy", "MIUIX")).forEach { (idx, ic, label) ->
                    val sel = current == idx
                    val bg = if (sel) mc.primary else mc.surfaceContainerHigh
                    val fg = if (sel) mc.onPrimary else mc.onSurface
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable {
                                if (!sel) scope.launch {
                                    delay(90)
                                    onPick(idx)
                                }
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(ic, null, Modifier.size(22.dp), tint = fg, fill = true)
                        MiuixText(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
                        if (idx == 1) {
                            MiuixText(
                                text = "Experimental",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (sel) mc.primary else mc.primary,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (sel) mc.onPrimary else mc.primary.copy(alpha = 0.14f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixSegments(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val mc = MiuixTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(mc.surfaceContainerHigh)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (on) mc.primary else Color.Transparent)
                    .clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                MiuixText(
                    label,
                    fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (on) mc.onPrimary else mc.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MiuixSettingsScreen(
    prefs: Prefs,
    store: Store,
    all: List<Video>,
    onRescan: () -> Unit,
    onClearAll: () -> Unit,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    onBack: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf<String?>(null) }
    var localQuery by remember { mutableStateOf(query) }
    LaunchedEffect(query) { localQuery = query }
    val activeQuery = localQuery
    val mc = MiuixTheme.colorScheme
    val cats = listOf(
        MiuixCat("playback", "play_circle", Color(0xFF3482FF), t("Playback"), t("Autoplay, skipping and controls")),
        MiuixCat("appearance", "palette", Color(0xFF9C5CFF), t("Appearance"), t("Theme, colors and layout")),
        MiuixCat("device", "smartphone", Color(0xFF18A979), t("Device"), t("Brightness, volume and Bluetooth")),
        MiuixCat("library", "video_library", Color(0xFFFF8A00), t("Library"), t("Scanning and hidden folders")),
        MiuixCat("data", "database", Color(0xFFE84A5F), t("Data"), t("History, favorites and reset")),
        MiuixCat("about", "info", Color(0xFF5C7AEA), t("About"), "Pebble Player"),
    )
    val cur = cats.firstOrNull { it.id == page }
    val hubScroll = rememberScrollState()
    val subScroll = rememberScrollState()
    LaunchedEffect(page) { if (page != null) subScroll.scrollTo(0) }

    PredictiveBack(page != null, { page = null }) {
        Column(Modifier.fillMaxSize().background(mc.background)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiuixIconButton(onClick = { if (page != null) page = null else onBack() }) {
                    Icon("arrow_back", t("Back"), Modifier.size(22.dp), tint = mc.onSurface, fill = true)
                }
                if (cur != null) MiuixFilledBadge(cur.icon, cur.tint, 34)
                Column(Modifier.weight(1f)) {
                    MiuixText(
                        cur?.title ?: t("Settings"),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = mc.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MiuixText(
                        cur?.sub ?: t("Make Pebble work the way you like"),
                        fontSize = 12.sp,
                        color = mc.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (page == null) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    MiuixTextField(
                        value = activeQuery,
                        onValueChange = { localQuery = it; onQueryChange(it) },
                        label = t("Search settings"),
                        singleLine = true,
                        leadingIcon = {
                            Icon("search", null, Modifier.padding(start = 12.dp).size(18.dp), tint = mc.onSurfaceVariantActions, fill = true)
                        },
                        trailingIcon = if (activeQuery.isNotEmpty()) {
                            {
                                MiuixIconButton(onClick = { localQuery = ""; onQueryChange("") }) {
                                    Icon("close", t("Clear"), Modifier.size(16.dp), tint = mc.onSurfaceVariantActions, fill = true)
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            AnimatedContent(
                targetState = page,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "miuixSetPage",
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { p ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(if (p == null) hubScroll else subScroll).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (p) {
                        null -> {
                            val shown = cats.filter {
                                activeQuery.isBlank() || it.title.contains(activeQuery, true) || it.sub.contains(activeQuery, true)
                            }
                            val hits = if (activeQuery.isBlank()) emptyList() else HITS.filter {
                                it.title.contains(activeQuery, true) || it.sub.contains(activeQuery, true)
                            }.map { if (it.icon.startsWith("skip_f:")) it.copy(icon = "skip_f:${prefs.skip}") else it }

                            if (shown.isEmpty() && hits.isEmpty()) {
                                MiuixCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon("info", null, Modifier.size(28.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                                        MiuixText(t("No results"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                                        MiuixText(t("Try another word."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                                    }
                                }
                            } else {
                                if (shown.isNotEmpty()) {
                                    MiuixSmallTitle(t("Settings").uppercase())
                                    MiuixCard(Modifier.fillMaxWidth()) {
                                        shown.forEachIndexed { idx, c ->
                                            MiuixArrowPreference(
                                                title = c.title,
                                                summary = c.sub,
                                                startAction = { MiuixFilledBadge(c.icon, c.tint) },
                                                onClick = { page = c.id },
                                            )
                                            if (idx < shown.lastIndex) MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
                                        }
                                    }
                                }
                                if (hits.isNotEmpty()) {
                                    MiuixSmallTitle("SETTINGS")
                                    MiuixCard(Modifier.fillMaxWidth()) {
                                        hits.forEachIndexed { idx, h ->
                                            val pageName = cats.firstOrNull { it.id == h.page }?.title ?: ""
                                            MiuixArrowPreference(
                                                title = h.title,
                                                summary = "$pageName · ${h.sub}",
                                                startAction = { MiuixFilledBadge(h.icon, mc.primary, 32) },
                                                onClick = { page = h.page },
                                            )
                                            if (idx < hits.lastIndex) MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                                        }
                                    }
                                }
                            }

                            if (activeQuery.isBlank()) {
                                MiuixSmallTitle(t("UI Style").uppercase())
                                MiuixUiStyleCard(prefs.uiStyle.coerceIn(0, 1)) { idx ->
                                    scope.launch { store.put(K.uiStyle, idx) }
                                }
                            }
                        }
                        "appearance" -> MiuixAppearancePage(prefs, store)
                        "playback" -> MiuixPlaybackPage(prefs, store)
                        "device" -> MiuixDevicePage()
                        "library" -> MiuixLibraryPage(prefs, store, all, onRescan)
                        "data" -> MiuixDataPage(prefs, store, all, onClearAll)
                        "about" -> MiuixAboutPage()
                    }
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiuixAppearancePage(prefs: Prefs, store: Store) {
    val scope = rememberCoroutineScope()
    val mc = MiuixTheme.colorScheme
    fun <T> put(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }
    val ctx = LocalContext.current
    val tvDetected = remember { isAndroidTv(ctx) }
    val ramMb = remember { totalRamMb(ctx) }
    val lowRamActive = resolveLowRam(ctx, prefs.lowRamMode)
    val tvActive = resolveTvMode(ctx, prefs.tvMode)
    val showTvSection = tvDetected || prefs.tvMode != 0 || prefs.lowRamMode != 0
    val dynOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !tvActive
    val useDyn = dynOk && prefs.dynamic
    val dark = when (prefs.theme) { 1 -> false; 2 -> true; else -> androidx.compose.foundation.isSystemInDarkTheme() }
    val themes = listOf(t("System"), t("Light"), t("Dark"))
    val colorName = if (useDyn) "Material You" else ACCENTS.firstOrNull { it.second == prefs.accent }?.first ?: t("Custom")
    var langOpen by remember { mutableStateOf(false) }
    val langIdx = Lang.order.indexOf(prefs.lang)
    val langName = if (langIdx >= 0) Lang.names[langIdx] else t("System default")

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiuixStatTile("contrast", themes[prefs.theme.coerceIn(0, 2)], t("Theme"), Modifier.weight(1f))
        MiuixStatTile("palette", colorName, t("Colors"), Modifier.weight(1f))
        MiuixStatTile(if (prefs.layout == 0) "grid_view" else "view_list", if (prefs.layout == 0) t("Grid") else t("List"), t("Layout"), Modifier.weight(1f))
    }

    if (showTvSection) {
        MiuixSmallTitle(t("TV Mode").uppercase())
        MiuixCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MiuixFilledBadge("tv", mc.primary, 36)
                Column(Modifier.weight(1f)) {
                    MiuixText(
                        if (tvDetected) t("Android TV detected") else t("TV Mode"),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = mc.onSurface,
                    )
                    MiuixText(
                        buildString {
                            if (ramMb > 0) append("RAM ${ramMb} MB · ")
                            append(if (lowRamActive) t("Low-RAM optimization active") else t("Standard memory profile"))
                        },
                        fontSize = 12.sp,
                        color = mc.onSurfaceVariantSummary,
                    )
                }
                MiuixText(
                    if (tvActive) "ON" else "OFF",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (tvActive) mc.onPrimary else mc.onSurfaceVariantSummary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (tvActive) mc.primary else mc.surfaceContainerHigh)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
            MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
            MiuixDropdownPreference(
                items = listOf(t("Auto"), t("On"), t("Off")),
                selectedIndex = prefs.tvMode.coerceIn(0, 2),
                title = t("TV Mode"),
                summary = t("Remote-friendly layout, D-pad focus highlights, and safe overscan margins."),
                startAction = { MiuixFilledBadge("tv", Color(0xFF3482FF)) },
                onSelectedIndexChange = { put(K.tvMode, it) },
            )
            MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
            MiuixDropdownPreference(
                items = listOf(t("Auto"), t("On"), t("Off")),
                selectedIndex = prefs.lowRamMode.coerceIn(0, 2),
                title = t("Low-RAM mode"),
                summary = t("Optimized for 1 GB RAM: smaller RGB565 thumbnails, tight cache, and capped video buffer."),
                startAction = { MiuixFilledBadge("memory", Color(0xFF18A979)) },
                onSelectedIndexChange = { put(K.lowRamMode, it) },
            )
        }
    }

    MiuixSmallTitle(t("UI Style").uppercase())
    MiuixUiStyleCard(prefs.uiStyle.coerceIn(0, 1)) { put(K.uiStyle, it) }

    MiuixSmallTitle(t("Theme").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixDropdownPreference(
            items = themes,
            selectedIndex = prefs.theme.coerceIn(0, 2),
            title = t("Mode"),
            summary = t("Follow the phone, or always use light or dark."),
            startAction = { MiuixFilledBadge("contrast", Color(0xFF9C5CFF)) },
            onSelectedIndexChange = { put(K.theme, it) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.amoled,
            onCheckedChange = { put(K.amoled, it) },
            title = t("Pure black dark mode"),
            summary = t("A true black background. Saves battery on OLED screens."),
            startAction = { MiuixFilledBadge("dark_mode", Color(0xFF5C7AEA)) },
        )
        if (!dark && prefs.amoled) {
            MiuixText(
                t("Pure black shows up when dark mode is on."),
                fontSize = 12.sp,
                color = mc.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 60.dp, end = 16.dp, bottom = 10.dp),
            )
        }
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixDropdownPreference(
            items = listOf(t("Fade"), t("Slide")),
            selectedIndex = prefs.tabAnim.coerceIn(0, 1),
            title = t("Tab animation"),
            summary = t("How the screen changes when you switch tabs."),
            startAction = { MiuixFilledBadge("tune", Color(0xFF3482FF)) },
            onSelectedIndexChange = { put(K.tabAnim, it) },
        )
    }

    MiuixSmallTitle(t("Language").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("Language"),
            summary = t("Choose the app language."),
            startAction = { MiuixFilledBadge("text_fields", Color(0xFF18A979)) },
            endActions = {
                MiuixText(langName, fontSize = 13.sp, color = mc.primary, fontWeight = FontWeight.Medium)
            },
            onClick = { langOpen = true },
        )
    }

    MiuixSmallTitle(t("Colors").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        if (dynOk) {
            MiuixSwitchPreference(
                checked = prefs.dynamic,
                onCheckedChange = { put(K.dyn, it) },
                title = "Material You",
                summary = t("Use colors from your wallpaper."),
                startAction = { MiuixFilledBadge("palette", mc.primary) },
            )
        }
        if (!useDyn) {
            if (dynOk) MiuixDivider(Modifier.padding(horizontal = 16.dp))
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixText(t("Selected color") + ": " + colorName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mc.onSurfaceVariantSummary)
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ACCENTS.forEach { (_, argb) ->
                        val sel = prefs.accent == argb
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Color(argb))
                                .then(if (sel) Modifier.border(2.5.dp, mc.onSurface, CircleShape) else Modifier)
                                .clickable { put(K.accent, argb) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (sel) Icon("check", null, Modifier.size(16.dp), tint = Color.White, fill = true)
                        }
                    }
                }
            }
        }
    }

    MiuixSmallTitle(t("Library look").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            LayoutPreview(prefs)
        }
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = listOf(t("Grid"), t("List")),
            selectedIndex = prefs.layout.coerceIn(0, 1),
            title = t("Layout"),
            summary = t("Cards in a grid, or one video per row."),
            startAction = { MiuixFilledBadge(if (prefs.layout == 0) "grid_view" else "view_list", Color(0xFFFF8A00)) },
            onSelectedIndexChange = { put(K.layout, it) },
        )
        if (prefs.layout == 0 && isPhoneScreen()) {
            val can3 = maxGridCols() >= 3
            MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
            MiuixDropdownPreference(
                items = if (can3) listOf("2", "3") else listOf("2"),
                selectedIndex = if (can3 && prefs.gridSize == 0) 1 else 0,
                title = t("Columns in landscape"),
                summary = if (can3) t("Cards per row when the phone is on its side. Portrait shows one.") else t("Your screen fits 2 per row when on its side. Portrait shows one."),
                startAction = { MiuixFilledBadge("cols_2", Color(0xFF3482FF)) },
                onSelectedIndexChange = { put(K.gridSize, if (can3 && it == 1) 0 else 1) },
            )
        }
        if (prefs.layout == 0 && !isPhoneScreen()) {
            MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
            MiuixDropdownPreference(
                items = listOf(t("Compact"), t("Normal"), t("Large")),
                selectedIndex = prefs.gridSize.coerceIn(0, 2),
                title = t("Card size"),
                summary = t("How big the video cards are in the grid."),
                startAction = { MiuixFilledBadge("zoom_in", Color(0xFF3482FF)) },
                onSelectedIndexChange = { put(K.gridSize, it) },
            )
        }
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixDropdownPreference(
            items = listOf(t("Newest"), t("Name"), t("Longest"), t("Largest")),
            selectedIndex = prefs.sort.coerceIn(0, 3),
            title = t("Sort by"),
            summary = t("The order of your videos."),
            startAction = { MiuixFilledBadge("sort", Color(0xFF5C7AEA)) },
            onSelectedIndexChange = { put(K.sort, it) },
        )
    }

    MiuixSmallTitle(t("Reset").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("Reset appearance"),
            summary = t("Theme, colors and library look go back to the defaults."),
            startAction = { MiuixFilledBadge("restart_alt", Color(0xFFE84A5F)) },
            onClick = {
                put(K.theme, 0); put(K.tabAnim, 0); put(K.dyn, true); put(K.accent, 0xFFE8502B.toInt())
                put(K.amoled, false); put(K.gridSize, 1); put(K.sort, 1)
            },
        )
    }

    if (langOpen) {
        LanguageDialog(prefs.lang, onPick = { put(K.lang, it) }, onDismiss = { langOpen = false })
    }
}

@Composable
private fun MiuixPlaybackPage(prefs: Prefs, store: Store) {
    val scope = rememberCoroutineScope()
    val mc = MiuixTheme.colorScheme
    fun <T> put(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }
    val skips = listOf(5, 10, 15, 30)
    val ups = listOf(5, 10, 15, 30)
    val holds = listOf(1.5f, 2f, 2.5f, 3f)
    val holdLabels = listOf("1.5x", "2x", "2.5x", "3x")
    val speedLabels = listOf("0.5x", "1x", "1.25x", "1.5x", "2x")
    val fits = listOf(t("Fit"), t("Zoom"), t("Stretch"))
    val skipI = skips.indexOf(prefs.skip).let { if (it < 0) 1 else it }
    val speedI = SPEEDS.indexOf(prefs.speed).let { if (it < 0) 1 else it }

    MiuixCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiuixFilledBadge("play_circle", Color(0xFF3482FF), 42)
            Column(Modifier.weight(1f)) {
                MiuixText(t("How videos play"), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = mc.onSurface)
                MiuixText(
                    (if (prefs.autoplay) t("Starts by itself") else t("Waits for you to press play")) + (if (prefs.resume) " · " + t("resumes") else ""),
                    fontSize = 12.sp,
                    color = mc.onSurfaceVariantSummary,
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiuixStatTile("skip_f:${skips[skipI]}", "${skips[skipI]}s", t("Skip step"), Modifier.weight(1f))
        MiuixStatTile("speed", speedLabels[speedI], t("Speed"), Modifier.weight(1f))
        MiuixStatTile("aspect_ratio", fits.getOrElse(prefs.fit) { t("Fit") }, t("Video fit"), Modifier.weight(1f))
    }

    MiuixSmallTitle(t("Starting a video").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixSwitchPreference(
            checked = prefs.autoplay,
            onCheckedChange = { put(K.autoplay, it) },
            title = t("Autoplay"),
            summary = t("Start as soon as a video opens."),
            startAction = { MiuixFilledBadge("play_circle", Color(0xFF3482FF)) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.autoNext,
            onCheckedChange = { put(K.autoNext, it) },
            title = t("Auto next"),
            summary = t("Play the next video when one ends. Off: an \"Up next\" countdown appears instead."),
            startAction = { MiuixFilledBadge("skip_next", Color(0xFF5C7AEA)) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixDropdownPreference(
            items = ups.map { "${it}s" },
            selectedIndex = ups.indexOf(prefs.upSecs).let { if (it < 0) 1 else it },
            title = t("Up next timer"),
            summary = t("How long the Up next countdown lasts before the next video plays."),
            startAction = { MiuixFilledBadge("timer", Color(0xFFFF8A00)) },
            onSelectedIndexChange = { put(K.upSecs, ups[it]) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.resume,
            onCheckedChange = { put(K.resume, it) },
            title = t("Resume where you stopped"),
            summary = t("Continue from your last position."),
            startAction = { MiuixFilledBadge("history", Color(0xFF18A979)) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.wake,
            onCheckedChange = { put(K.wake, it) },
            title = t("Keep screen on"),
            summary = t("The screen stays awake while a video plays."),
            startAction = { MiuixFilledBadge("smartphone", Color(0xFF9C5CFF)) },
        )
    }

    MiuixSmallTitle(t("Leaving the app").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixSwitchPreference(
            checked = prefs.autoPip,
            onCheckedChange = { put(K.autoPip, it) },
            title = t("Auto picture-in-picture"),
            summary = t("A playing video becomes a floating window when you leave the app."),
            startAction = { MiuixFilledBadge("open_in_new", Color(0xFF3482FF)) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.bgPlay,
            onCheckedChange = { put(K.bgPlay, it) },
            title = t("Keep playing when screen is off"),
            summary = t("The video keeps playing after the screen turns off. If off, it pauses."),
            startAction = { MiuixFilledBadge("music_note", Color(0xFFE84A5F)) },
        )
    }

    MiuixSmallTitle(t("Controls").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixDropdownPreference(
            items = skips.map { "${it}s" },
            selectedIndex = skipI,
            title = t("Skip step"),
            summary = t("How far the skip buttons and double-tap jump."),
            startAction = { MiuixFilledBadge("skip_f:${skips[skipI]}", Color(0xFF3482FF)) },
            onSelectedIndexChange = { put(K.skip, skips[it]) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixDropdownPreference(
            items = speedLabels,
            selectedIndex = speedI,
            title = t("Default speed"),
            summary = t("The speed every video starts at."),
            startAction = { MiuixFilledBadge("speed", Color(0xFFFF8A00)) },
            onSelectedIndexChange = { put(K.speed, SPEEDS[it]) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixDropdownPreference(
            items = holdLabels,
            selectedIndex = holds.indexOf(prefs.holdSpeed).let { if (it < 0) 1 else it },
            title = t("Hold to speed up"),
            summary = t("Press and hold the video to play faster. Let go to go back."),
            startAction = { MiuixFilledBadge("bolt", Color(0xFF9C5CFF)) },
            onSelectedIndexChange = { put(K.holdSpeed, holds[it]) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixDropdownPreference(
            items = fits,
            selectedIndex = prefs.fit.coerceIn(0, 2),
            title = t("Video fit"),
            summary = t("How the picture fills the screen."),
            startAction = { MiuixFilledBadge("aspect_ratio", Color(0xFF18A979)) },
            onSelectedIndexChange = { put(K.fit, it) },
        )
    }

    MiuixSmallTitle(t("Screen").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixSwitchPreference(
            checked = prefs.autoFs,
            onCheckedChange = { put(K.autoFs, it) },
            title = t("Rotate with the video"),
            summary = t("Wide videos go landscape automatically."),
            startAction = { MiuixFilledBadge("screen_rotation", Color(0xFF3482FF)) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixDropdownPreference(
            items = listOf(t("Auto"), t("Portrait"), t("Landscape")),
            selectedIndex = prefs.orient.coerceIn(0, 2),
            title = t("Screen rotation"),
            summary = t("Lock the player to one direction, or let it follow the phone."),
            startAction = { MiuixFilledBadge("smartphone", Color(0xFF5C7AEA)) },
            onSelectedIndexChange = { put(K.orient, it) },
        )
    }

    MiuixSmallTitle(t("Headphones").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixDropdownPreference(
            items = listOf(t("Pause"), t("Keep playing")),
            selectedIndex = prefs.onLost.coerceIn(0, 1),
            title = t("If Bluetooth or headphones disconnect"),
            summary = t("What the video does when the sound device goes away."),
            startAction = { MiuixFilledBadge("headphones", Color(0xFFE84A5F)) },
            onSelectedIndexChange = { put(K.onLost, it) },
        )
    }
}

private fun miuixOutputName(d: AudioDeviceInfo): String? = when (d.type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> t("Phone speaker")
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> t("Earpiece")
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> t("Wired headphones")
    AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> t("USB audio")
    AudioDeviceInfo.TYPE_HDMI -> "HDMI"
    else -> if (isBt(d)) "Bluetooth" else null
}

@Composable
private fun MiuixDevicePage() {
    val ctx = LocalContext.current
    val mc = MiuixTheme.colorScheme
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var canWrite by remember { mutableStateOf(Settings.System.canWrite(ctx)) }
    val wl = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { canWrite = Settings.System.canWrite(ctx) }
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var vol by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    var bri by remember { mutableFloatStateOf(readBrightness(ctx)) }
    var auto by remember {
        mutableStateOf(
            try { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC } catch (_: Exception) { false }
        )
    }
    fun setVol(v: Float) { vol = v.coerceIn(0f, maxVol.toFloat()); am.setStreamVolume(AudioManager.STREAM_MUSIC, vol.roundToInt(), 0) }
    fun setBri(v: Float) {
        bri = v.coerceIn(1f, 255f); auto = false
        try {
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, bri.toInt())
        } catch (_: Exception) {}
    }
    fun setAuto(on: Boolean) {
        auto = on
        try {
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, if (on) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        } catch (_: Exception) {}
    }
    DisposableEffect(Unit) {
        val obs = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                bri = readBrightness(ctx)
                auto = try { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC } catch (_: Exception) { false }
            }
        }
        ctx.contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, obs)
        ctx.contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE), false, obs)
        val rc = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { vol = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() }
        }
        ContextCompat.registerReceiver(ctx, rc, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { ctx.contentResolver.unregisterContentObserver(obs); try { ctx.unregisterReceiver(rc) } catch (_: Exception) {} }
    }
    val battery by produceState(Pair(-1, false)) {
        while (true) {
            val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val st = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            value = Pair(if (level < 0) -1 else level * 100 / scale.coerceAtLeast(1), st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL)
            delay(5000)
        }
    }
    val (batLevel, charging) = battery
    val hz = remember { ((ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f).roundToInt() }
    val dm = ctx.resources.displayMetrics
    val volPct = (vol / maxVol * 100).roundToInt()
    val briPct = (bri / 255f * 100).roundToInt()

    MiuixCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiuixFilledBadge("phone_android", Color(0xFF18A979), 40)
                Column {
                    MiuixText("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = mc.onSurface)
                    MiuixText("Android ${Build.VERSION.RELEASE} · $hz Hz", fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                }
            }
            MiuixLinearProgress(progress = (batLevel / 100f).coerceIn(0.02f, 1f), modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(if (charging) "bolt" else "battery_full", null, Modifier.size(16.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                MiuixText(
                    if (batLevel < 0) t("Battery level unavailable") else t("Battery {0}%", batLevel) + if (charging) " · Charging" else "",
                    fontSize = 12.sp,
                    color = mc.onSurfaceVariantSummary,
                )
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiuixStatTile("volume_up", "$volPct%", t("Volume"), Modifier.weight(1f))
        MiuixStatTile("brightness_high", if (canWrite) "$briPct%" else "—", t("Brightness"), Modifier.weight(1f))
        MiuixStatTile("refresh", "$hz Hz", t("Refresh rate"), Modifier.weight(1f))
    }

    MiuixSmallTitle(t("Sound").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixSliderPreference(
            value = vol,
            onValueChange = { setVol(it) },
            title = t("Media volume"),
            summary = t("Level {0} of {1}", vol.roundToInt(), maxVol),
            valueText = "$volPct%",
            valueRange = 0f..maxVol.toFloat(),
            steps = (maxVol - 1).coerceAtLeast(0),
            startAction = { MiuixFilledBadge(if (vol <= 0f) "volume_off" else "volume_up", Color(0xFF3482FF)) },
        )
        MiuixSegments(
            listOf(t("Mute"), "25%", "50%", "75%", t("Max")),
            VOL_PRESETS.indexOfFirst { abs(vol / maxVol - it) < 0.07f },
        ) { setVol(maxVol * VOL_PRESETS[it]) }
    }

    val outs = remember(vol) { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { miuixOutputName(it) != null }.distinctBy { it.id } }
    MiuixCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MiuixFilledBadge("speaker", Color(0xFF5C7AEA))
            Column {
                MiuixText(t("Sound outputs"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = mc.onSurface)
                MiuixText(t("Where sound can play right now."), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
            }
        }
        if (outs.isEmpty()) {
            MiuixText(t("No outputs found."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary, modifier = Modifier.padding(14.dp))
        } else {
            outs.forEachIndexed { idx, d ->
                val kind = miuixOutputName(d) ?: ""
                val ic = if (isBt(d)) "bluetooth" else if (d.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) "speaker" else "headphones"
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(ic, null, Modifier.size(20.dp), tint = mc.primary, fill = true)
                    Column(Modifier.weight(1f)) {
                        MiuixText(d.productName.toString().ifBlank { kind }, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = mc.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        MiuixText(kind, fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                    }
                }
                if (idx < outs.lastIndex) MiuixDivider(Modifier.padding(start = 46.dp, end = 16.dp))
            }
        }
    }

    MiuixSmallTitle(t("Screen").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        if (canWrite) {
            MiuixSliderPreference(
                value = bri,
                onValueChange = { setBri(it) },
                title = t("Brightness"),
                summary = if (auto) t("Adaptive · {0}%", briPct) else "$briPct%",
                valueText = "$briPct%",
                valueRange = 1f..255f,
                startAction = { MiuixFilledBadge(if (auto) "brightness_auto" else "brightness_high", Color(0xFFFF8A00)) },
            )
            MiuixSegments(
                listOf(t("Low"), t("Medium"), t("High"), t("Max")),
                if (auto) -1 else BRI_PRESETS.indexOfFirst { abs(bri / 255f - it) < 0.12f },
            ) { setBri(255f * BRI_PRESETS[it]) }
            MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
            MiuixSwitchPreference(
                checked = auto,
                onCheckedChange = { setAuto(it) },
                title = t("Adaptive brightness"),
                summary = t("Let the phone match the light around you."),
                startAction = { MiuixFilledBadge("brightness_auto", Color(0xFF18A979)) },
            )
        } else {
            MiuixArrowPreference(
                title = t("Brightness"),
                summary = t("Allow Pebble to change system settings to control brightness."),
                startAction = { MiuixFilledBadge("brightness_high", Color(0xFFFF8A00)) },
                endActions = { MiuixText(t("Allow"), fontSize = 13.sp, color = mc.primary, fontWeight = FontWeight.SemiBold) },
                onClick = { wl.launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))) },
            )
        }
    }

    MiuixSmallTitle("BLUETOOTH")
    var btOk by remember { mutableStateOf(Build.VERSION.SDK_INT < 31 || ctx.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) }
    val askBt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { btOk = it }
    if (!btOk) {
        MiuixCard(Modifier.fillMaxWidth()) {
            MiuixArrowPreference(
                title = t("Nearby devices"),
                summary = t("Allow access to show real Bluetooth names."),
                startAction = { MiuixFilledBadge("bluetooth", Color(0xFF3482FF)) },
                endActions = { MiuixText(t("Allow"), fontSize = 13.sp, color = mc.primary, fontWeight = FontWeight.SemiBold) },
                onClick = { askBt.launch(Manifest.permission.BLUETOOTH_CONNECT) },
            )
        }
    } else {
        val adapter = remember { (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter }
        fun readName() = try { adapter?.name ?: "" } catch (_: SecurityException) { "" }
        fun readOn() = try { adapter?.isEnabled == true } catch (_: SecurityException) { false }
        var name by remember { mutableStateOf(readName()) }
        var btOn by remember { mutableStateOf(readOn()) }
        var msg by remember { mutableStateOf("") }
        var failed by remember { mutableStateOf(false) }
        val enableBt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            btOn = readOn()
            if (btOn && name.isBlank()) name = readName()
        }
        MiuixCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiuixFilledBadge("bluetooth", Color(0xFF3482FF))
                    Column(Modifier.weight(1f)) {
                        MiuixText(t("Phone name"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = mc.onSurface)
                        MiuixText(t("How other devices see this phone."), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                    }
                }
                MiuixTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = t("Bluetooth name"),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (adapter != null && !btOn) {
                    MiuixButton(
                        onClick = { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon("bluetooth", null, Modifier.size(16.dp), tint = mc.onSurface, fill = true)
                        Spacer(Modifier.width(6.dp))
                        MiuixText(t("Turn on Bluetooth"), fontSize = 13.sp, color = mc.onSurface)
                    }
                }
                MiuixButton(
                    onClick = {
                        btOn = readOn()
                        failed = false
                        msg = when {
                            !btOn -> { failed = true; t("Turn on Bluetooth first.") }
                            else -> try {
                                if (adapter?.setName(name.trim()) == true) t("Name updated") else { failed = true; t("Couldn't change the name") }
                            } catch (_: SecurityException) { failed = true; t("Permission denied") }
                        }
                    },
                    enabled = adapter != null && name.isNotBlank(),
                    colors = MiuixButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon("check", null, Modifier.size(16.dp), tint = mc.onPrimary, fill = true)
                    Spacer(Modifier.width(6.dp))
                    MiuixText(t("Apply name"), fontSize = 13.sp, color = mc.onPrimary, fontWeight = FontWeight.SemiBold)
                }
                if (failed && btOn) {
                    MiuixTextButton(
                        text = t("Open Bluetooth settings"),
                        onClick = { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (msg.isNotEmpty()) MiuixText(msg, fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
            }
        }
        val bt = remember(btOk, vol) { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { isBt(it) } }
        MiuixCard(Modifier.fillMaxWidth()) {
            MiuixArrowPreference(
                title = t("Connected audio"),
                summary = if (bt.isEmpty()) t("No Bluetooth audio connected.") else bt.joinToString { it.productName.toString() },
                startAction = { MiuixFilledBadge("devices", if (bt.isNotEmpty()) mc.primary else mc.onSurfaceVariantSummary) },
                onClick = {},
            )
        }
    }

    MiuixSmallTitle(t("This device").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(title = t("Model"), summary = Build.MODEL, startAction = { MiuixFilledBadge("phone_android", Color(0xFF18A979)) }, onClick = {})
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(title = "Android", summary = t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT), startAction = { MiuixFilledBadge("memory", Color(0xFF9C5CFF)) }, onClick = {})
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(title = t("Screen"), summary = "${dm.widthPixels} × ${dm.heightPixels}", startAction = { MiuixFilledBadge("screenshot_monitor", Color(0xFF3482FF)) }, onClick = {})
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(title = t("Refresh rate"), summary = "$hz Hz", startAction = { MiuixFilledBadge("refresh", Color(0xFFFF8A00)) }, onClick = {})
    }
}

private data class MiuixFol(val path: String, val name: String, val count: Int, val bytes: Long)

@Composable
private fun MiuixLibraryPage(prefs: Prefs, store: Store, all: List<Video>, onRescan: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mc = MiuixTheme.colorScheme
    var q by remember { mutableStateOf("") }
    val folders = remember(all, prefs.blacklist) {
        val found = all.groupBy { it.path }.map { (p, l) -> MiuixFol(p, l.first().folder, l.size, l.sumOf { it.size }) }
        val seen = found.map { it.path }.toSet()
        (found + prefs.blacklist.filter { it !in seen }.map { MiuixFol(it, it.trimEnd('/').substringAfterLast('/'), 0, 0L) })
            .sortedWith { x, y -> NaturalOrder.compare(x.name, y.name) }
    }
    val hidden = folders.count { it.path in prefs.blacklist }
    val shownVideos = all.count { it.path !in prefs.blacklist }
    val list = folders.filter { q.isBlank() || it.name.contains(q, true) || it.path.contains(q, true) }

    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("{0} videos found", all.size),
            summary = t("In {0} folders · {1}", folders.size, fmtSize(all.sumOf { it.size })),
            startAction = { MiuixFilledBadge("refresh", Color(0xFFFF8A00)) },
            endActions = {
                MiuixText(t("Scan again"), fontSize = 13.sp, color = mc.primary, fontWeight = FontWeight.SemiBold)
            },
            onClick = onRescan,
        )
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiuixStatTile("movie", "$shownVideos", t("Shown"), Modifier.weight(1f))
        MiuixStatTile("folder", "${folders.size - hidden}", t("Folders"), Modifier.weight(1f))
        MiuixStatTile("visibility_off", "$hidden", t("Hidden"), Modifier.weight(1f))
    }

    if (folders.size > 6) {
        MiuixTextField(
            value = q,
            onValueChange = { q = it },
            label = t("Search folders"),
            singleLine = true,
            leadingIcon = { Icon("search", null, Modifier.padding(start = 12.dp).size(18.dp), tint = mc.onSurfaceVariantActions, fill = true) },
            trailingIcon = if (q.isNotEmpty()) {
                {
                    MiuixIconButton(onClick = { q = "" }) {
                        Icon("close", t("Clear"), Modifier.size(16.dp), tint = mc.onSurfaceVariantActions, fill = true)
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    MiuixSmallTitle("${t("Folders").uppercase()} · ${folders.size}")
    MiuixCard(Modifier.fillMaxWidth()) {
        if (list.isEmpty()) {
            MiuixText(t("No folders yet. Tap Scan again to find your videos."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary, modifier = Modifier.padding(16.dp))
        } else {
            list.forEachIndexed { idx, f ->
                val off = f.path in prefs.blacklist
                MiuixSwitchPreference(
                    checked = !off,
                    onCheckedChange = { scope.launch { store.toggleBlacklist(f.path) } },
                    title = f.name.ifBlank { t("Videos") },
                    summary = (if (off) t("Hidden from your library") else videoCount(f.count) + " · ${fmtSize(f.bytes)}") + "\n" + f.path,
                    startAction = { MiuixFilledBadge(if (off) "folder" else "folder_open", if (off) mc.onSurfaceVariantSummary else Color(0xFFFF8A00)) },
                )
                if (idx < list.lastIndex) MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
            }
        }
    }

    if (hidden > 0) {
        MiuixSmallTitle(t("Hidden").uppercase())
        MiuixCard(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixText(t("{0} folder(s) are hidden from Home, Library and search.", hidden), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                MiuixButton(
                    onClick = { scope.launch { prefs.blacklist.toList().forEach { store.toggleBlacklist(it) } } },
                    colors = MiuixButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon("folder_open", null, Modifier.size(16.dp), tint = mc.onPrimary, fill = true)
                    Spacer(Modifier.width(6.dp))
                    MiuixText(t("Show all folders"), color = mc.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MiuixDataPage(prefs: Prefs, store: Store, all: List<Video>, onClearAll: () -> Unit) {
    val ctx = LocalContext.current
    val app = LocalApp.current
    val mc = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    val coverVer = ThumbCache.ver.intValue
    var appBytes by remember { mutableLongStateOf(0L) }
    var free by remember { mutableLongStateOf(0L) }
    var total by remember { mutableLongStateOf(1L) }
    var covers by remember { mutableIntStateOf(0) }
    LaunchedEffect(coverVer, prefs.progress.size, prefs.favs.size) {
        withContext(Dispatchers.IO) {
            val st = StatFs(Environment.getDataDirectory().path)
            free = st.availableBytes
            total = st.totalBytes.coerceAtLeast(1L)
            appBytes = listOf(ctx.filesDir, ctx.cacheDir).sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            covers = app.media.coverFile(0L).parentFile?.listFiles()?.size ?: 0
        }
    }
    val used = ((total - free).toFloat() / total).coerceIn(0.02f, 1f)

    MiuixCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiuixFilledBadge("database", Color(0xFFE84A5F), 40)
                Column {
                    MiuixText(t("Device storage"), fontWeight = FontWeight.Bold, color = mc.onSurface)
                    MiuixText(t("{0} free of {1}", fmtSize(free), fmtSize(total)), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                }
            }
            MiuixLinearProgress(progress = used, modifier = Modifier.fillMaxWidth())
            MiuixText(t("Pebble keeps {0} on this phone", fmtSize(appBytes)), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiuixStatTile("history", "${prefs.progress.size}", t("In history"), Modifier.weight(1f))
        MiuixStatTile("favorite", "${prefs.favs.size}", t("Favorites"), Modifier.weight(1f))
        MiuixStatTile("movie", "${all.size}", t("Videos"), Modifier.weight(1f))
    }

    MiuixSmallTitle(t("Clean up").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixConfirmRow("delete_sweep", t("Clear watch history"), t("Forget where you stopped in every video."), t("Clear"), prefs.progress.isNotEmpty()) { scope.launch { store.clearHistory() } }
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixConfirmRow("heart_broken", t("Clear favorites"), t("Remove the heart from every video."), t("Clear"), prefs.favs.isNotEmpty()) { scope.launch { store.clearFavs() } }
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixConfirmRow("hide_image", t("Remove cover images"), t("Back to the original thumbnails ({0} set).", covers), t("Remove"), covers > 0) {
            app.media.coverFile(0L).parentFile?.listFiles()?.forEach { it.delete() }
            ThumbCache.clear()
            ThumbCache.ver.intValue++
        }
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixConfirmRow("restart_alt", t("Reset settings"), t("Return every option to its default."), t("Reset"), true) { scope.launch { store.resetSettings() } }
    }

    MiuixSmallTitle(t("Danger zone").uppercase())
    MiuixCard(Modifier.fillMaxWidth(), colors = MiuixCardDefaults.defaultColors(color = mc.errorContainer.copy(alpha = 0.55f))) {
        MiuixConfirmRow(
            "cleaning_services",
            t("Clear app data"),
            t("Delete everything Pebble keeps on this phone: history, favorites, settings and your profile."),
            t("Clear all"),
            true,
            danger = true,
            onConfirm = onClearAll,
        )
    }
}

@Composable
private fun MiuixConfirmRow(icon: String, title: String, summary: String, action: String, enabled: Boolean, danger: Boolean = false, onConfirm: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    val mc = MiuixTheme.colorScheme
    LaunchedEffect(armed) { if (armed) { delay(3000); armed = false } }
    val accent = if (danger || armed) mc.error else mc.primary
    MiuixArrowPreference(
        modifier = Modifier.alpha(if (enabled) 1f else 0.55f),
        title = if (armed) t("Tap again to confirm") else title,
        summary = summary,
        enabled = enabled,
        startAction = { MiuixFilledBadge(if (armed) "check" else icon, accent) },
        endActions = {
            MiuixText(
                when {
                    armed -> t("Confirm")
                    !enabled -> t("Nothing to clear")
                    else -> action
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (!enabled) mc.onSurfaceVariantSummary else accent,
            )
        },
        onClick = {
            if (armed) { armed = false; onConfirm() } else armed = true
        },
    )
}

@Composable
private fun MiuixUpdateRow() {
    val ctx = LocalContext.current
    val mc = MiuixTheme.colorScheme
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<UpdateInfo?>(null) }
    MiuixArrowPreference(
        title = t("Check for updates"),
        summary = if (busy) t("Checking…") else t("Version {0}", currentVersion(ctx)),
        enabled = !busy,
        startAction = { MiuixFilledBadge("system_update", Color(0xFF3482FF)) },
        endActions = {
            Icon("refresh", null, Modifier.size(18.dp), tint = mc.onSurfaceVariantSummary, fill = true)
        },
        onClick = {
            busy = true
            scope.launch {
                val r = fetchUpdate(ctx)
                busy = false
                r.onSuccess { u -> if (u == null) pebbleToast(ctx, t("You're up to date")) else found = u }
                    .onFailure { pebbleToast(ctx, t("Couldn't check for updates")) }
            }
        },
    )
    found?.let { u -> UpdateDialog(u, { found = null }, { skipVersion(ctx, u.version); found = null }) }
}

@Composable
private fun MiuixAboutPage() {
    val ctx = LocalContext.current
    val mc = MiuixTheme.colorScheme
    val version = currentVersion(ctx)
    val pi = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0) } catch (_: Exception) { null } }
    val build = if (pi == null) "?" else if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toString() else @Suppress("DEPRECATION") pi.versionCode.toString()
    val updated = pi?.let { DateFormat.getDateInstance(DateFormat.MEDIUM, appLocale()).format(Date(it.lastUpdateTime)) } ?: "—"
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    val device = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    val android = "Android " + t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
    val info = "Pebble Player v$version\n${ctx.packageName}\n$device\n$android\nABI: $abi"

    MiuixCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StaticMark(64.dp)
            MiuixText("Pebble Player", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = mc.onSurface)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(CircleShape).background(mc.primary).padding(horizontal = 12.dp, vertical = 4.dp)) {
                    MiuixText("v$version", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mc.onPrimary)
                }
                MiuixExperimentalBadge()
            }
            MiuixText("MIUIX · HyperOS UI", fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
        }
    }

    MiuixCard(Modifier.fillMaxWidth()) { MiuixUpdateRow() }

    MiuixSmallTitle(t("App info").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(title = t("Version"), summary = t("{0} (build {1})", version, build), startAction = { MiuixFilledBadge("info", Color(0xFF5C7AEA)) }, onClick = {})
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(title = t("Package"), summary = ctx.packageName, startAction = { MiuixFilledBadge("dns", Color(0xFF9C5CFF)) }, onClick = {})
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(title = t("Last updated"), summary = updated, startAction = { MiuixFilledBadge("calendar_month", Color(0xFFFF8A00)) }, onClick = {})
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(title = t("Requires"), summary = t("Android 10 or newer"), startAction = { MiuixFilledBadge("phone_android", Color(0xFF18A979)) }, onClick = {})
    }

    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("Copy app info"),
            startAction = { MiuixFilledBadge("content_copy", Color(0xFF3482FF)) },
            onClick = {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Pebble Player", info))
                pebbleToast(ctx, t("Copied"))
            },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(
            title = t("Share Pebble Player"),
            startAction = { MiuixFilledBadge("share", Color(0xFF18A979)) },
            onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Pebble Player – a calm, fast video player\n$PEBBLE_REPO")
                ctx.startActivity(Intent.createChooser(send, t("Share Pebble Player")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(
            title = t("Source code on GitHub"),
            startAction = { MiuixFilledBadge("open_in_new", Color(0xFF5C7AEA)) },
            onClick = {
                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PEBBLE_REPO)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Exception) { pebbleToast(ctx, t("No browser found")) }
            },
        )
    }
}
