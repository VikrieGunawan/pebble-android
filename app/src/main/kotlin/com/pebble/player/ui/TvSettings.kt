package com.pebble.player.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.view.Display
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val TV_REPO_URL = "https://github.com/VikrieGunawan/pebble-android"
private val TV_SKIPS = listOf(5, 10, 15, 30)
private val TV_UPS = listOf(5, 10, 15, 30)
private val TV_HOLDS = listOf(1.5f, 2f, 2.5f, 3f)

/**
 * Dedicated Android TV / Google TV settings pane backed by a LazyColumn so D-pad navigation
 * automatically scrolls every row, preview card, and About item cleanly into view.
 */
@Composable
fun TvSettingsPane(
    categoryId: String,
    prefs: Prefs,
    store: Store,
    all: List<Video>,
    onRescan: () -> Unit,
    onClearAll: () -> Unit,
) {
    val ctx = LocalContext.current
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    fun <T> put(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }

    // Dialog states lifted outside LazyColumn so they compose reliably.
    var langOpen by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var foundUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }

    // Device state.
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    val outs = remember(vol) { listOutputs(am) }

    // Storage state for Data tab.
    val coverVer = ThumbCache.ver.intValue
    var appBytes by remember { mutableLongStateOf(0L) }
    var free by remember { mutableLongStateOf(0L) }
    var total by remember { mutableLongStateOf(1L) }
    var covers by remember { mutableIntStateOf(0) }

    LaunchedEffect(categoryId, coverVer, prefs.progress.size, prefs.favs.size) {
        if (categoryId == "data") {
            withContext(Dispatchers.IO) {
                val st = StatFs(Environment.getDataDirectory().path)
                free = st.availableBytes
                total = st.totalBytes.coerceAtLeast(1L)
                appBytes = listOf(ctx.filesDir, ctx.cacheDir)
                    .sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
                covers = app.media.coverFile(0L).parentFile?.listFiles()?.size ?: 0
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(end = 6.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (categoryId) {
            "appearance" -> tvAppearanceItems(
                prefs = prefs,
                ctx = ctx,
                store = store,
                scope = scope,
                onOpenLang = { langOpen = true },
            )
            "playback" -> tvPlaybackItems(
                prefs = prefs,
                store = store,
                scope = scope,
            )
            "device" -> tvDeviceItems(
                ctx = ctx,
                vol = vol,
                maxVol = maxVol,
                outs = outs,
                onSetVol = { next ->
                    val clamped = next.coerceIn(0, maxVol)
                    vol = clamped
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
                },
            )
            "library" -> tvLibraryItems(
                prefs = prefs,
                all = all,
                onRescan = onRescan,
                onToggleBlacklist = { path -> scope.launch { store.toggleBlacklist(path) } },
                onShowAll = { scope.launch { prefs.blacklist.toList().forEach { store.toggleBlacklist(it) } } },
            )
            "data" -> tvDataItems(
                prefs = prefs,
                all = all,
                free = free,
                total = total,
                appBytes = appBytes,
                covers = covers,
                onConfirm = { confirmAction = it },
            )
            else -> tvAboutItems(
                ctx = ctx,
                checkingUpdate = checkingUpdate,
                onCheckUpdate = {
                    if (!checkingUpdate) {
                        checkingUpdate = true
                        scope.launch {
                            val r = fetchUpdate(ctx)
                            checkingUpdate = false
                            r.onSuccess { u -> if (u == null) pebbleToast(ctx, t("You're up to date")) else foundUpdate = u }
                                .onFailure { pebbleToast(ctx, t("Couldn't check for updates")) }
                        }
                    }
                },
            )
        }
    }

    if (langOpen) {
        LanguageDialog(
            cur = prefs.lang,
            onPick = { put(K.lang, it) },
            onDismiss = { langOpen = false },
        )
    }

    foundUpdate?.let { u ->
        UpdateDialog(
            info = u,
            onLater = { foundUpdate = null },
            onSkip = { skipVersion(ctx, u.version); foundUpdate = null },
        )
    }

    confirmAction?.let { act ->
        val (title, body, onYes) = when (act) {
            "history" -> Triple(t("Clear watch history"), t("Forget where you stopped in every video.")) {
                scope.launch { store.clearHistory() }
            }
            "favs" -> Triple(t("Clear favorites"), t("Remove the heart from every video.")) {
                scope.launch { store.clearFavs() }
            }
            "covers" -> Triple(t("Remove cover images"), t("Back to the original thumbnails ({0} set).", covers)) {
                app.media.coverFile(0L).parentFile?.listFiles()?.forEach { it.delete() }
                ThumbCache.clear()
                ThumbCache.ver.intValue++
            }
            "reset" -> Triple(t("Reset settings"), t("Return every option to its default.")) {
                scope.launch { store.resetSettings() }
            }
            else -> Triple(t("Clear app data"), t("Delete everything Pebble keeps on this phone: history, favorites, settings and your profile.")) {
                onClearAll()
            }
        }
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = {
                TextButton({
                    confirmAction = null
                    onYes()
                }) { Text(t("Clear")) }
            },
            dismissButton = { TextButton({ confirmAction = null }) { Text(t("Cancel")) } },
        )
    }
}

@Composable
private fun TvGroupLabel(icon: String, label: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            label.uppercase(),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
private fun TvSettingRow(
    icon: String,
    title: String,
    subtitle: String? = null,
    valueText: String? = null,
    accentIcon: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    trailingIcon: String? = null,
    onClick: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val cs = MaterialTheme.colorScheme
    val accent = if (danger) cs.error else cs.primary
    var focused by remember { mutableStateOf(false) }

    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam && enabled) 1.012f else 1f,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused && enabled -> tvP.focusBg
            danger -> cs.errorContainer.copy(alpha = if (tvP.isLight) 0.55f else 0.24f)
            else -> tvP.card
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowBg",
    )
    val titleColor by animateColorAsState(
        targetValue = when {
            focused && enabled -> tvP.focusFg
            danger -> if (tvP.isLight) cs.error else Color(0xFFFFB4AB)
            else -> tvP.text
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowTitle",
    )
    val subColor by animateColorAsState(
        targetValue = when {
            focused && enabled -> tvP.focusFg.copy(alpha = 0.78f)
            else -> tvP.textMuted
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowSub",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.48f)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(
                width = if (focused && enabled) 2.dp else 1.dp,
                color = if (focused && enabled) tvP.focusBorder else tvP.cardBorder,
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    when {
                        focused && enabled -> if (tvP.isLight) tvP.focusFg.copy(alpha = 0.18f) else accent
                        accentIcon || danger -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.24f)
                        else -> tvP.chipBg
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(22.dp),
                tint = when {
                    focused && enabled -> if (tvP.isLight) tvP.focusFg else Color.White
                    accentIcon || danger -> accent
                    else -> tvP.text.copy(alpha = 0.88f)
                },
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                color = titleColor,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    color = subColor,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 17.sp,
                )
            }
        }
        if (!valueText.isNullOrBlank()) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (focused && enabled) {
                            if (tvP.isLight) tvP.focusFg.copy(alpha = 0.2f) else accent.copy(alpha = 0.16f)
                        } else {
                            tvP.chipBg
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    valueText,
                    color = if (focused && enabled) {
                        if (tvP.isLight) tvP.focusFg else accent
                    } else {
                        tvP.text
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
        if (trailingIcon != null) {
            Icon(
                trailingIcon,
                null,
                Modifier.size(20.dp),
                tint = if (focused && enabled) tvP.focusFg else tvP.textMuted,
            )
        }
    }
}

@Composable
private fun TvSettingToggle(
    icon: String,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }

    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.012f else 1f,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetTogScale",
    )
    val bg by animateColorAsState(
        targetValue = if (focused) tvP.focusBg else tvP.card,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetTogBg",
    )
    val titleColor = if (focused) tvP.focusFg else tvP.text
    val subColor = if (focused) tvP.focusFg.copy(alpha = 0.78f) else tvP.textMuted

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) tvP.focusBorder else if (checked) accent.copy(alpha = 0.35f) else tvP.cardBorder,
                shape = RoundedCornerShape(20.dp),
            )
            .clickable { onChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    when {
                        focused && tvP.isLight -> tvP.focusFg.copy(alpha = 0.18f)
                        focused && checked -> accent
                        focused -> Color(0xFFE6E2F0)
                        checked -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.25f)
                        else -> tvP.chipBg
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(22.dp),
                tint = when {
                    focused && tvP.isLight -> tvP.focusFg
                    focused && checked -> Color.White
                    focused -> Color(0xFF2B253A)
                    checked -> accent
                    else -> tvP.text.copy(alpha = 0.78f)
                },
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = titleColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, color = subColor, style = MaterialTheme.typography.bodySmall, lineHeight = 17.sp)
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    when {
                        focused && tvP.isLight -> tvP.focusFg.copy(alpha = if (checked) 0.24f else 0.12f)
                        checked && focused -> accent
                        checked -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.26f)
                        focused -> Color(0xFFE6E2F0)
                        else -> tvP.chipBg
                    },
                )
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text(
                if (checked) t("On") else t("Off"),
                color = when {
                    focused && tvP.isLight -> tvP.focusFg
                    checked && focused -> Color.White
                    checked -> accent
                    focused -> Color(0xFF2B253A)
                    else -> tvP.textMuted
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Non-action preview/info row that IS D-pad focusable so users can highlight it,
 * read details clearly, and smoothly auto-scroll through About, Device, and Data panes.
 */
@Composable
private fun TvSettingInfoRow(icon: String, label: String, value: String) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }

    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.01f else 1f,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetInfoScale",
    )
    val bg by animateColorAsState(
        targetValue = if (focused) accent.copy(alpha = if (tvP.isLight) 0.14f else 0.20f) else tvP.card,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetInfoBg",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .focusable()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) accent else tvP.cardBorder,
                shape = RoundedCornerShape(18.dp),
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = accent)
        Text(
            label,
            color = if (focused) tvP.text else tvP.textMuted,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            color = if (focused) accent else tvP.text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.tvAppearanceItems(
    prefs: Prefs,
    ctx: Context,
    store: Store,
    scope: kotlinx.coroutines.CoroutineScope,
    onOpenLang: () -> Unit,
) {
    fun <T> onPut(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }
    val tvDetected = isAndroidTv(ctx)
    val ramMb = totalRamMb(ctx)
    val lowRamActive = resolveLowRam(ctx, prefs.lowRamMode)
    val tvModes = listOf(t("Auto"), t("On"), t("Off"))
    val themes = listOf(t("System"), t("Light"), t("Dark"))
    val sizes = listOf(t("Compact"), t("Normal"), t("Large"))
    val sorts = listOf(t("Newest"), t("Name"), t("Longest"), t("Largest"))
    val langIdx = Lang.order.indexOf(prefs.lang)
    val langName = if (langIdx >= 0) Lang.names[langIdx] else t("System default")

    item(key = "app_grp_tv") { TvGroupLabel("tv", t("TV Mode")) }
    item(key = "app_tv_mode") {
        TvSettingRow(
            icon = "tv",
            title = t("TV Mode"),
            subtitle = if (tvDetected) t("Android TV detected") + " · " + t("Remote-friendly layout, D-pad focus highlights, and safe overscan margins.")
            else t("Remote-friendly layout, D-pad focus highlights, and safe overscan margins."),
            valueText = tvModes[prefs.tvMode.coerceIn(0, 2)],
            accentIcon = resolveTvMode(ctx, prefs.tvMode),
        ) { onPut(K.tvMode, (prefs.tvMode + 1) % 3) }
    }
    item(key = "app_low_ram") {
        TvSettingRow(
            icon = "memory",
            title = t("Low-RAM mode"),
            subtitle = buildString {
                if (ramMb > 0) append("RAM $ramMb MB · ")
                append(if (lowRamActive) t("Low-RAM optimization active") else t("Standard memory profile"))
            },
            valueText = tvModes[prefs.lowRamMode.coerceIn(0, 2)],
            accentIcon = lowRamActive,
        ) { onPut(K.lowRamMode, (prefs.lowRamMode + 1) % 3) }
    }

    item(key = "app_grp_theme") { TvGroupLabel("contrast", t("Theme")) }
    item(key = "app_theme") {
        TvSettingRow(
            icon = when (prefs.theme) { 1 -> "light_mode"; 2 -> "dark_mode"; else -> "contrast" },
            title = t("Mode"),
            subtitle = t("Follow the phone, or always use light or dark."),
            valueText = themes[prefs.theme.coerceIn(0, 2)],
            accentIcon = true,
        ) { onPut(K.theme, (prefs.theme + 1) % 3) }
    }
    item(key = "app_amoled") {
        TvSettingToggle(
            icon = "dark_mode",
            title = t("Pure black dark mode"),
            subtitle = t("A true black background. Saves battery on OLED screens."),
            checked = prefs.amoled,
        ) { onPut(K.amoled, it) }
    }

    item(key = "app_grp_lang") { TvGroupLabel("text_fields", t("Language")) }
    item(key = "app_lang") {
        TvSettingRow(
            icon = "text_fields",
            title = t("Language"),
            subtitle = t("Choose the app language."),
            valueText = langName,
            accentIcon = true,
            trailingIcon = "chevron_right",
            onClick = onOpenLang,
        )
    }

    item(key = "app_grp_colors") { TvGroupLabel("palette", t("Colors")) }
    item(key = "app_colors") {
        val tvP = rememberTvPalette()
        val accent = MaterialTheme.colorScheme.primary
        var cardFocused by remember { mutableStateOf(false) }
        val colorName = ACCENTS.firstOrNull { it.second == prefs.accent }?.first ?: t("Custom")
        Column(
            Modifier
                .fillMaxWidth()
                .onFocusChanged { cardFocused = it.hasFocus }
                .clip(RoundedCornerShape(22.dp))
                .background(tvP.card)
                .border(
                    width = if (cardFocused) 2.dp else 1.dp,
                    color = if (cardFocused) accent else tvP.cardBorder,
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon("palette", null, Modifier.size(20.dp), tint = accent)
                Text(t("Colors"), color = tvP.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(colorName, color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ACCENTS.forEach { (name, argb) ->
                    val sel = prefs.accent == argb
                    var focused by remember { mutableStateOf(false) }
                    Box(
                        Modifier
                            .size(46.dp)
                            .onFocusChanged { focused = it.isFocused || it.hasFocus }
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (focused) 3.5.dp else if (sel) 2.5.dp else 1.dp,
                                color = if (focused) tvP.focusBorder else if (sel) tvP.text.copy(alpha = 0.9f) else tvP.cardBorder,
                                shape = CircleShape,
                            )
                            .clickable { onPut(K.accent, argb) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sel) Icon("check", name, Modifier.size(22.dp), tint = Color.White)
                    }
                }
            }
        }
    }

    item(key = "app_grp_look") { TvGroupLabel("grid_view", t("Library look")) }
    item(key = "app_grid") {
        TvSettingRow(
            icon = "zoom_in",
            title = t("Card size"),
            subtitle = t("How big the video cards are in the grid."),
            valueText = sizes[prefs.gridSize.coerceIn(0, 2)],
            accentIcon = true,
        ) { onPut(K.gridSize, (prefs.gridSize + 1) % 3) }
    }
    item(key = "app_sort") {
        TvSettingRow(
            icon = "sort",
            title = t("Sort by"),
            subtitle = t("The order of your videos."),
            valueText = sorts[prefs.sort.coerceIn(0, 3)],
            accentIcon = true,
        ) { onPut(K.sort, (prefs.sort + 1) % 4) }
    }

    item(key = "app_grp_reset") { TvGroupLabel("restart_alt", t("Reset")) }
    item(key = "app_reset") {
        TvSettingRow(
            icon = "restart_alt",
            title = t("Reset appearance"),
            subtitle = t("Theme, colors and library look go back to the defaults."),
            valueText = t("Reset"),
        ) {
            onPut(K.theme, 0)
            onPut(K.tabAnim, 0)
            onPut(K.accent, 0xFFE8502B.toInt())
            onPut(K.amoled, false)
            onPut(K.gridSize, 1)
            onPut(K.sort, 1)
        }
    }
}

private fun LazyListScope.tvPlaybackItems(
    prefs: Prefs,
    store: Store,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    fun <T> onPut(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }
    val skipI = TV_SKIPS.indexOf(prefs.skip).let { if (it < 0) 1 else it }
    val upI = TV_UPS.indexOf(prefs.upSecs).let { if (it < 0) 1 else it }
    val speedI = SPEEDS.indexOf(prefs.speed).let { if (it < 0) 1 else it }
    val holdI = TV_HOLDS.indexOf(prefs.holdSpeed).let { if (it < 0) 1 else it }
    val fits = listOf(t("Fit"), t("Zoom"), t("Stretch"))

    item(key = "pb_grp_start") { TvGroupLabel("play_arrow", t("Starting a video")) }
    item(key = "pb_auto") {
        TvSettingToggle("play_circle", t("Autoplay"), t("Start as soon as a video opens."), prefs.autoplay) { onPut(K.autoplay, it) }
    }
    item(key = "pb_next") {
        TvSettingToggle("skip_next", t("Auto next"), t("Play the next video when one ends. Off: an \"Up next\" countdown appears instead."), prefs.autoNext) { onPut(K.autoNext, it) }
    }
    item(key = "pb_up") {
        TvSettingRow(
            icon = "timer",
            title = t("Up next timer"),
            subtitle = t("How long the Up next countdown lasts before the next video plays."),
            valueText = "${TV_UPS[upI]}s",
            accentIcon = true,
        ) { onPut(K.upSecs, TV_UPS[(upI + 1) % TV_UPS.size]) }
    }
    item(key = "pb_resume") {
        TvSettingToggle("history", t("Resume where you stopped"), t("Continue from your last position."), prefs.resume) { onPut(K.resume, it) }
    }
    item(key = "pb_wake") {
        TvSettingToggle("tv", t("Keep screen on"), t("The screen stays awake while a video plays."), prefs.wake) { onPut(K.wake, it) }
    }

    item(key = "pb_grp_ctrl") { TvGroupLabel("tune", t("Controls")) }
    item(key = "pb_skip") {
        TvSettingRow(
            icon = "skip_f:${TV_SKIPS[skipI]}",
            title = t("Skip step"),
            subtitle = t("How far the skip buttons and double-tap jump."),
            valueText = "${TV_SKIPS[skipI]}s",
            accentIcon = true,
        ) { onPut(K.skip, TV_SKIPS[(skipI + 1) % TV_SKIPS.size]) }
    }
    item(key = "pb_speed") {
        TvSettingRow(
            icon = "speed",
            title = t("Default speed"),
            subtitle = t("The speed every video starts at."),
            valueText = fmtSpeed(SPEEDS[speedI]),
            accentIcon = true,
        ) { onPut(K.speed, SPEEDS[(speedI + 1) % SPEEDS.size]) }
    }
    item(key = "pb_hold") {
        TvSettingRow(
            icon = "bolt",
            title = t("Hold to speed up"),
            subtitle = t("Press and hold the video to play faster. Let go to go back."),
            valueText = fmtSpeed(TV_HOLDS[holdI]),
            accentIcon = true,
        ) { onPut(K.holdSpeed, TV_HOLDS[(holdI + 1) % TV_HOLDS.size]) }
    }
    item(key = "pb_fit") {
        TvSettingRow(
            icon = "aspect_ratio",
            title = t("Video fit"),
            subtitle = t("How the picture fills the screen."),
            valueText = fits[prefs.fit.coerceIn(0, 2)],
            accentIcon = true,
        ) { onPut(K.fit, (prefs.fit + 1) % 3) }
    }

    item(key = "pb_grp_hp") { TvGroupLabel("headphones", t("Headphones")) }
    item(key = "pb_lost") {
        TvSettingRow(
            icon = "headphones",
            title = t("If Bluetooth or headphones disconnect"),
            subtitle = t("What the video does when the sound device goes away."),
            valueText = if (prefs.onLost == 1) t("Keep playing") else t("Pause"),
            accentIcon = true,
        ) { onPut(K.onLost, if (prefs.onLost == 1) 0 else 1) }
    }
}

private fun LazyListScope.tvDeviceItems(
    ctx: Context,
    vol: Int,
    maxVol: Int,
    outs: List<AudioDeviceInfo>,
    onSetVol: (Int) -> Unit,
) {
    val ramMb = totalRamMb(ctx)
    val hz = ((ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager)
        .getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f).roundToInt()
    val dm = ctx.resources.displayMetrics
    val volPct = (vol.toFloat() / maxVol * 100).roundToInt()
    val uniqueOuts = outs.distinctBy { it.id }

    item(key = "dev_grp_sound") { TvGroupLabel("volume_up", t("Sound")) }
    item(key = "dev_vol_bar") {
        val tvP = rememberTvPalette()
        val accent = MaterialTheme.colorScheme.primary
        var cardFocused by remember { mutableStateOf(false) }
        Row(
            Modifier
                .fillMaxWidth()
                .onFocusChanged { cardFocused = it.hasFocus }
                .clip(RoundedCornerShape(20.dp))
                .background(if (cardFocused) accent.copy(alpha = if (tvP.isLight) 0.12f else 0.16f) else tvP.card)
                .border(
                    width = if (cardFocused) 2.dp else 1.dp,
                    color = if (cardFocused) accent else tvP.cardBorder,
                    shape = RoundedCornerShape(20.dp),
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(if (vol == 0) "volume_off" else "volume_up", null, Modifier.size(24.dp), tint = accent)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${t("Media volume")} · $volPct%", color = tvP.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(
                    progress = { vol.toFloat() / maxVol },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                    color = accent,
                    trackColor = tvP.chipBg,
                    drawStopIndicator = {},
                )
            }
            TvActionPill("−", height = 42.dp) { onSetVol(vol - 1) }
            TvActionPill("+", height = 42.dp) { onSetVol(vol + 1) }
        }
    }
    item(key = "dev_mute") {
        TvSettingRow(
            icon = if (vol == 0) "volume_off" else "volume_up",
            title = if (vol == 0) t("Unmute") else t("Mute"),
            subtitle = t("Level {0} of {1}", vol, maxVol),
            valueText = "$volPct%",
            accentIcon = vol > 0,
        ) { onSetVol(if (vol == 0) (maxVol / 2).coerceAtLeast(1) else 0) }
    }

    item(key = "dev_grp_outs") { TvGroupLabel("speaker", t("Sound outputs")) }
    if (uniqueOuts.isEmpty()) {
        item(key = "dev_out_empty") {
            TvSettingInfoRow("speaker", t("Sound outputs"), t("No outputs found."))
        }
    } else {
        items(uniqueOuts, key = { "dev_out_${it.id}" }) { d ->
            TvSettingInfoRow(audioIcon(d), deviceLabel(d), audioKind(d))
        }
    }

    item(key = "dev_grp_info") { TvGroupLabel("info", t("This device")) }
    item(key = "dev_model") {
        TvSettingInfoRow("tv", t("Model"), "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}")
    }
    item(key = "dev_android") {
        TvSettingInfoRow("memory", "Android", t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
    }
    if (ramMb > 0) {
        item(key = "dev_ram") { TvSettingInfoRow("memory", "RAM", "$ramMb MB") }
    }
    item(key = "dev_screen") {
        TvSettingInfoRow("screenshot_monitor", t("Screen"), "${dm.widthPixels} × ${dm.heightPixels}")
    }
    item(key = "dev_hz") {
        TvSettingInfoRow("refresh", t("Refresh rate"), "$hz Hz")
    }
}

private fun LazyListScope.tvLibraryItems(
    prefs: Prefs,
    all: List<Video>,
    onRescan: () -> Unit,
    onToggleBlacklist: (String) -> Unit,
    onShowAll: () -> Unit,
) {
    val found = all.groupBy { it.path }.map { (p, l) -> Triple(p, l.first().folder, l.size) }
    val seen = found.map { it.first }.toSet()
    val folders = (found + prefs.blacklist.filter { it !in seen }.map { Triple(it, it.trimEnd('/').substringAfterLast('/'), 0) })
        .sortedWith { x, y -> NaturalOrder.compare(x.second, y.second) }
    val hidden = folders.count { it.first in prefs.blacklist }

    item(key = "lib_grp") { TvGroupLabel("video_library", t("Library")) }
    item(key = "lib_scan") {
        TvSettingRow(
            icon = "refresh",
            title = t("Scan again"),
            subtitle = t("{0} videos found", all.size) + " · " + t("In {0} folders · {1}", folders.size, fmtSize(all.sumOf { it.size })),
            valueText = t("Scan again"),
            accentIcon = true,
            onClick = onRescan,
        )
    }
    if (hidden > 0) {
        item(key = "lib_show_all") {
            TvSettingRow(
                icon = "folder_open",
                title = t("Show all folders"),
                subtitle = t("{0} folder(s) are hidden from Home, Library and search.", hidden),
                valueText = "$hidden",
                onClick = onShowAll,
            )
        }
    }

    item(key = "lib_grp_folders") { TvGroupLabel("folder", "${t("Folders")} (${folders.size})") }
    if (folders.isEmpty()) {
        item(key = "lib_empty") {
            TvSettingInfoRow("folder", t("Folders"), t("No folders yet. Tap Scan again to find your videos."))
        }
    } else {
        items(folders, key = { "lib_f_${it.first}" }) { (path, name, count) ->
            val off = path in prefs.blacklist
            TvSettingToggle(
                icon = if (off) "folder" else "folder_open",
                title = name.ifBlank { t("Videos") },
                subtitle = if (off) t("Hidden from your library") else videoCount(count),
                checked = !off,
            ) { onToggleBlacklist(path) }
        }
    }
}

private fun LazyListScope.tvDataItems(
    prefs: Prefs,
    all: List<Video>,
    free: Long,
    total: Long,
    appBytes: Long,
    covers: Int,
    onConfirm: (String) -> Unit,
) {
    val used = ((total - free).toFloat() / total).coerceIn(0f, 1f)

    item(key = "data_grp_storage") { TvGroupLabel("database", t("Device storage")) }
    item(key = "data_storage_card") {
        val tvP = rememberTvPalette()
        val lowRam = LocalLowRam.current
        val accent = MaterialTheme.colorScheme.primary
        var focused by remember { mutableStateOf(false) }
        val sc by animateFloatAsState(
            targetValue = if (focused && !lowRam) 1.01f else 1f,
            animationSpec = tween(if (lowRam) 0 else 130),
            label = "tvStorageScale",
        )
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = sc
                    scaleY = sc
                }
                .onFocusChanged { focused = it.isFocused || it.hasFocus }
                .focusable()
                .clip(RoundedCornerShape(20.dp))
                .background(if (focused) accent.copy(alpha = if (tvP.isLight) 0.14f else 0.20f) else tvP.card)
                .border(
                    width = if (focused) 2.dp else 1.dp,
                    color = if (focused) accent else tvP.cardBorder,
                    shape = RoundedCornerShape(20.dp),
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon("database", null, Modifier.size(20.dp), tint = accent)
                Text(t("{0} free of {1}", fmtSize(free), fmtSize(total)), color = tvP.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(fmtSize(appBytes), color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
            }
            LinearProgressIndicator(
                progress = { used },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = accent,
                trackColor = tvP.chipBg,
                drawStopIndicator = {},
            )
            Text(
                "${t("In history")}: ${prefs.progress.size} · ${t("Favorites")}: ${prefs.favs.size} · ${t("Videos")}: ${all.size}",
                color = tvP.textMuted,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    item(key = "data_grp_clean") { TvGroupLabel("cleaning_services", t("Clean up")) }
    item(key = "data_clear_hist") {
        TvSettingRow(
            icon = "delete_sweep",
            title = t("Clear watch history"),
            subtitle = t("Forget where you stopped in every video."),
            valueText = if (prefs.progress.isNotEmpty()) "${prefs.progress.size}" else t("Off"),
            enabled = prefs.progress.isNotEmpty(),
        ) { onConfirm("history") }
    }
    item(key = "data_clear_favs") {
        TvSettingRow(
            icon = "heart_broken",
            title = t("Clear favorites"),
            subtitle = t("Remove the heart from every video."),
            valueText = if (prefs.favs.isNotEmpty()) "${prefs.favs.size}" else t("Off"),
            enabled = prefs.favs.isNotEmpty(),
        ) { onConfirm("favs") }
    }
    item(key = "data_clear_covers") {
        TvSettingRow(
            icon = "hide_image",
            title = t("Remove cover images"),
            subtitle = t("Back to the original thumbnails ({0} set).", covers),
            valueText = if (covers > 0) "$covers" else "0",
            enabled = covers > 0,
        ) { onConfirm("covers") }
    }
    item(key = "data_reset") {
        TvSettingRow(
            icon = "restart_alt",
            title = t("Reset settings"),
            subtitle = t("Return every option to its default."),
            valueText = t("Reset"),
        ) { onConfirm("reset") }
    }

    item(key = "data_grp_danger") { TvGroupLabel("warning", t("Danger zone")) }
    item(key = "data_clear_all") {
        TvSettingRow(
            icon = "cleaning_services",
            title = t("Clear app data"),
            subtitle = t("Delete everything Pebble keeps on this phone: history, favorites, settings and your profile."),
            valueText = t("Clear all"),
            danger = true,
        ) { onConfirm("all") }
    }
}

private fun LazyListScope.tvAboutItems(
    ctx: Context,
    checkingUpdate: Boolean,
    onCheckUpdate: () -> Unit,
) {
    val version = currentVersion(ctx)
    val pi = try { ctx.packageManager.getPackageInfo(ctx.packageName, 0) } catch (_: Exception) { null }
    val build = if (pi == null) "?" else if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toString() else @Suppress("DEPRECATION") pi.versionCode.toString()
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    val device = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    val android = "Android " + t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
    val info = "Pebble Player v$version\n${ctx.packageName}\n$device\n$android\nABI: $abi"

    item(key = "about_hero") {
        val tvP = rememberTvPalette()
        val lowRam = LocalLowRam.current
        val accent = MaterialTheme.colorScheme.primary
        var focused by remember { mutableStateOf(false) }
        val sc by animateFloatAsState(
            targetValue = if (focused && !lowRam) 1.01f else 1f,
            animationSpec = tween(if (lowRam) 0 else 130),
            label = "tvAboutHeroScale",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = sc
                    scaleY = sc
                }
                .onFocusChanged { focused = it.isFocused || it.hasFocus }
                .focusable()
                .clip(RoundedCornerShape(24.dp))
                .background(accent.copy(alpha = when {
                    focused && tvP.isLight -> 0.18f
                    focused -> 0.28f
                    tvP.isLight -> 0.10f
                    else -> 0.16f
                }))
                .border(
                    width = if (focused) 2.5.dp else 1.dp,
                    color = if (focused) accent else accent.copy(alpha = 0.30f),
                    shape = RoundedCornerShape(24.dp),
                )
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            StaticMark(62.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Pebble Player", color = tvP.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "v$version · ${t("Android 10 or newer")}",
                    color = accent,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    t("A calm, fast video player built with Material 3 Expressive."),
                    color = tvP.textMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    item(key = "about_grp_info") { TvGroupLabel("info", t("App info")) }
    item(key = "about_version") { TvSettingInfoRow("info", t("Version"), t("{0} (build {1})", version, build)) }
    item(key = "about_pkg") { TvSettingInfoRow("label", t("Package"), ctx.packageName) }
    item(key = "about_abi") { TvSettingInfoRow("memory", "ABI", abi) }
    item(key = "about_req") { TvSettingInfoRow("settings", t("Requires"), t("Android 10 or newer")) }

    item(key = "about_grp_upd") { TvGroupLabel("sync", t("Updates")) }
    item(key = "about_check_upd") {
        TvSettingRow(
            icon = "system_update",
            title = t("Check for updates"),
            subtitle = if (checkingUpdate) t("Checking…") else t("Version {0}", version),
            valueText = if (checkingUpdate) "…" else t("Check"),
            accentIcon = true,
            enabled = !checkingUpdate,
            trailingIcon = "refresh",
            onClick = onCheckUpdate,
        )
    }

    item(key = "about_grp_share") { TvGroupLabel("share", t("Share Pebble Player")) }
    item(key = "about_copy") {
        TvSettingRow(
            icon = "content_copy",
            title = t("Copy app info"),
            subtitle = "v$version · $device",
            trailingIcon = "chevron_right",
        ) {
            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                .setPrimaryClip(ClipData.newPlainText("Pebble Player", info))
            pebbleToast(ctx, t("Copied"))
        }
    }
    item(key = "about_share") {
        TvSettingRow(
            icon = "share",
            title = t("Share Pebble Player"),
            subtitle = TV_REPO_URL,
            trailingIcon = "chevron_right",
        ) {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Pebble Player – a calm, fast video player\n$TV_REPO_URL")
            ctx.startActivity(Intent.createChooser(send, t("Share Pebble Player")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    item(key = "about_github") {
        TvSettingRow(
            icon = "open_in_new",
            title = t("Source code on GitHub"),
            subtitle = TV_REPO_URL,
            trailingIcon = "chevron_right",
        ) {
            try {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TV_REPO_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                pebbleToast(ctx, t("No browser found"))
            }
        }
    }
}
