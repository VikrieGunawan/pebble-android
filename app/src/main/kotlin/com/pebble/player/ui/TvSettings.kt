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
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.Preferences
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val TV_REPO_URL = "https://github.com/VikrieGunawan/pebble-android"
private val TV_SKIPS = listOf(5, 10, 15, 30)
private val TV_UPS = listOf(5, 10, 15, 30)
private val TV_HOLDS = listOf(1.5f, 2f, 2.5f, 3f)

/**
 * Registers the focused TV Settings item with the parent right-pane focus tracker
 * so returning from the left category menu restores this exact item without scroll jumping.
 * Scrolling into view is handled in a single jitter-free pass by EdgeMarginBringIntoViewSpec.
 */
@Composable
private fun Modifier.tvAutoScrollOnFocus(focused: Boolean, @Suppress("UNUSED_PARAMETER") extraPadDp: Int = 28): Modifier {
    val tracker = LocalTvPaneTracker.current
    val req = remember { FocusRequester() }
    LaunchedEffect(focused, tracker) {
        if (focused) tracker?.invoke(req)
    }
    return this.focusRequester(req)
}

/**
 * Dedicated Android TV / Google TV settings pane.
 * Uses a vertical-scroll Column (all items composed) with BringIntoViewRequester on every item
 * so D-pad Up/Down reliably visits every row, info box, and About card and auto-scrolls smoothly.
 */
@Composable
fun TvSettingsPane(
    categoryId: String,
    prefs: Prefs,
    store: Store,
    all: List<Video>,
    scrollState: ScrollState = rememberScrollState(),
    firstFocusReq: FocusRequester = remember { FocusRequester() },
    onRescan: () -> Unit,
    onClearAll: () -> Unit,
) {
    val ctx = LocalContext.current
    val app = LocalApp.current
    val scope = rememberCoroutineScope()

    var langOpen by remember { mutableStateOf(false) }
    var colorOpen by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<String?>(null) }
    var foundUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }

    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    val outs = remember(vol) { listOutputs(am) }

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

    val density = LocalDensity.current
    val paneSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(marginPx = with(density) { 26.dp.toPx() })
    }
    CompositionLocalProvider(
        LocalBringIntoViewSpec provides (LocalBringIntoViewSpec.current.takeIf { it is EdgeMarginBringIntoViewSpec } ?: paneSpec),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = 6.dp, bottom = 44.dp, end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (categoryId) {
            "appearance" -> TvAppearanceSection(
                prefs = prefs,
                ctx = ctx,
                store = store,
                firstFocusReq = firstFocusReq,
                onOpenLang = { langOpen = true },
                onOpenColors = { colorOpen = true },
            )
            "playback" -> TvPlaybackSection(
                prefs = prefs,
                store = store,
                firstFocusReq = firstFocusReq,
            )
            "device" -> TvDeviceSection(
                ctx = ctx,
                vol = vol,
                maxVol = maxVol,
                outs = outs,
                firstFocusReq = firstFocusReq,
                onSetVol = { next ->
                    val clamped = next.coerceIn(0, maxVol)
                    vol = clamped
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
                },
            )
            "library" -> TvLibrarySection(
                prefs = prefs,
                all = all,
                firstFocusReq = firstFocusReq,
                onRescan = onRescan,
                onToggleBlacklist = { path -> scope.launch { store.toggleBlacklist(path) } },
                onShowAll = { scope.launch { prefs.blacklist.toList().forEach { store.toggleBlacklist(it) } } },
            )
            "data" -> TvDataSection(
                prefs = prefs,
                all = all,
                free = free,
                total = total,
                appBytes = appBytes,
                covers = covers,
                firstFocusReq = firstFocusReq,
                onConfirm = { confirmAction = it },
            )
            else -> TvAboutSection(
                ctx = ctx,
                checkingUpdate = checkingUpdate,
                firstFocusReq = firstFocusReq,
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
    }

    if (langOpen) {
        LanguageDialog(
            cur = prefs.lang,
            onPick = { lang -> scope.launch { store.put(K.lang, lang) } },
            onDismiss = { langOpen = false },
        )
    }

    if (colorOpen) {
        TvColorPickerDialog(
            currentAccent = prefs.accent,
            onPick = { argb -> scope.launch { store.put(K.accent, argb) } },
            onDismiss = { colorOpen = false },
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
            .padding(top = 10.dp, bottom = 0.dp, start = 4.dp),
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
    swatchColor: Color? = null,
    accentIcon: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    trailingIcon: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val cs = MaterialTheme.colorScheme
    val accent = if (danger) cs.error else cs.primary
    var focused by remember { mutableStateOf(false) }

    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) (if (enabled) 1.012f else 1.006f) else 1f,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused && enabled -> tvP.focusBg
            focused && !enabled -> accent.copy(alpha = if (tvP.isLight) 0.10f else 0.16f)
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

    val interactionMod = if (enabled) {
        Modifier.tvClickable(onClick = onClick)
    } else {
        Modifier.focusable()
    }

    Row(
        modifier
            .fillMaxWidth()
            .tvAutoScrollOnFocus(focused)
            .alpha(if (enabled) 1f else if (focused) 0.78f else 0.48f)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(20.dp),
                accent = accent,
                idleBorder = tvP.cardBorder,
                borderWidth = 2.dp,
            )
            .then(interactionMod)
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
                        focused && enabled -> tvP.focusFg.copy(alpha = 0.22f)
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
                    focused && enabled -> tvP.focusFg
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
                    lineHeight = 18.sp,
                )
            }
        }
        if (!valueText.isNullOrBlank() || swatchColor != null) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (focused && enabled) tvP.focusFg else tvP.chipBg)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (swatchColor != null) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(1.5.dp, if (focused && enabled) tvP.focusBg.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.65f), CircleShape),
                    )
                }
                if (!valueText.isNullOrBlank()) {
                    Text(
                        valueText,
                        color = if (focused && enabled) tvP.focusBg else tvP.text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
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
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }

    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) (if (enabled) 1.012f else 1.006f) else 1f,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetTogScale",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused && enabled -> tvP.focusBg
            focused && !enabled -> accent.copy(alpha = if (tvP.isLight) 0.10f else 0.16f)
            else -> tvP.card
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetTogBg",
    )
    val titleColor = if (focused && enabled) tvP.focusFg else tvP.text
    val subColor = if (focused && enabled) tvP.focusFg.copy(alpha = 0.80f) else tvP.textMuted
    val interactionMod = if (enabled) {
        Modifier.tvClickable { onChange(!checked) }
    } else {
        Modifier.focusable()
    }

    Row(
        modifier
            .fillMaxWidth()
            .tvAutoScrollOnFocus(focused)
            .alpha(if (enabled) 1f else if (focused) 0.78f else 0.48f)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(20.dp),
                accent = accent,
                idleBorder = if (checked && enabled) accent.copy(alpha = 0.35f) else tvP.cardBorder,
                borderWidth = 2.dp,
            )
            .then(interactionMod)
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
                        focused && enabled -> tvP.focusFg.copy(alpha = 0.22f)
                        checked && enabled -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.25f)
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
                    focused && enabled -> tvP.focusFg
                    checked && enabled -> accent
                    else -> tvP.text.copy(alpha = 0.72f)
                },
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = titleColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, color = subColor, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp)
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(
                    when {
                        focused && enabled && checked -> tvP.focusFg
                        focused && enabled -> tvP.focusFg.copy(alpha = 0.22f)
                        checked && enabled -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.26f)
                        else -> tvP.chipBg
                    },
                )
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text(
                if (checked) t("On") else t("Off"),
                color = when {
                    focused && enabled && checked -> tvP.focusBg
                    focused && enabled -> tvP.focusFg
                    checked && enabled -> accent
                    else -> tvP.textMuted
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * Non-action preview/info box that is D-pad focusable and auto-scrolls smoothly.
 * Automatically switches to a stacked layout for long values so labels never wrap per letter.
 */
@Composable
private fun TvSettingInfoRow(icon: String, label: String, value: String) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }
    val stacked = value.length > 26 || label.length > 22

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
            .tvAutoScrollOnFocus(focused)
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
        if (stacked) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    label,
                    color = if (focused) tvP.text else tvP.textMuted,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    value,
                    color = if (focused) accent else tvP.text,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 19.sp,
                )
            }
        } else {
            Text(
                label,
                color = if (focused) tvP.text else tvP.textMuted,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(0.42f),
            )
            Text(
                value,
                color = if (focused) accent else tvP.text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.58f),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvAppearanceSection(
    prefs: Prefs,
    ctx: Context,
    store: Store,
    firstFocusReq: FocusRequester,
    onOpenLang: () -> Unit,
    onOpenColors: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    fun <T> onPut(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }

    val tvP = rememberTvPalette()
    val ramMb = remember { totalRamMb(ctx) }
    val lowRamActive = resolveLowRam(ctx, prefs.lowRamMode)
    val tvModes = listOf(t("Auto"), t("On"), t("Off"))
    val themes = listOf(t("System"), t("Light"), t("Dark"))
    val sizes = listOf(t("Compact"), t("Normal"), t("Large"))
    val sorts = listOf(t("Newest"), t("Name"), t("Longest"), t("Largest"))
    val langIdx = Lang.order.indexOf(prefs.lang)
    val langName = if (langIdx >= 0) Lang.names[langIdx] else t("System default")
    val isDarkMode = !tvP.isLight
    val colorName = ACCENTS.firstOrNull { it.second == prefs.accent }?.first ?: t("Custom")

    TvGroupLabel("memory", t("Low-RAM mode"))
    TvSettingRow(
        icon = "memory",
        title = t("Low-RAM mode"),
        subtitle = buildString {
            if (ramMb > 0) append("RAM $ramMb MB · ")
            append(if (lowRamActive) t("Low-RAM optimization active") else t("Standard memory profile"))
        },
        valueText = tvModes[prefs.lowRamMode.coerceIn(0, 2)],
        accentIcon = lowRamActive,
        modifier = Modifier.focusRequester(firstFocusReq),
    ) { onPut(K.lowRamMode, (prefs.lowRamMode + 1) % 3) }

    TvGroupLabel("contrast", t("Theme"))
    TvSettingRow(
        icon = when (prefs.theme) { 1 -> "light_mode"; 2 -> "dark_mode"; else -> "contrast" },
        title = t("Mode"),
        subtitle = t("Follow the phone, or always use light or dark."),
        valueText = themes[prefs.theme.coerceIn(0, 2)],
        accentIcon = true,
    ) { onPut(K.theme, (prefs.theme + 1) % 3) }
    TvSettingToggle(
        icon = "dark_mode",
        title = t("Pure black dark mode"),
        subtitle = if (isDarkMode) t("A true black background. Saves battery on OLED screens.")
        else t("Pure black shows up when dark mode is on."),
        checked = prefs.amoled,
        enabled = isDarkMode,
    ) { onPut(K.amoled, it) }

    TvGroupLabel("text_fields", t("Language"))
    TvSettingRow(
        icon = "text_fields",
        title = t("Language"),
        subtitle = t("Choose the app language."),
        valueText = langName,
        accentIcon = true,
        trailingIcon = "chevron_right",
        onClick = onOpenLang,
    )

    TvGroupLabel("palette", t("Colors"))
    TvSettingRow(
        icon = "palette",
        title = t("Colors"),
        subtitle = t("Choose the accent color for Pebble Player."),
        valueText = colorName,
        swatchColor = Color(prefs.accent),
        accentIcon = true,
        trailingIcon = "chevron_right",
        onClick = onOpenColors,
    )

    TvGroupLabel("grid_view", t("Library look"))
    TvSettingRow(
        icon = "zoom_in",
        title = t("Card size"),
        subtitle = t("How big the video cards are in the grid."),
        valueText = sizes[prefs.gridSize.coerceIn(0, 2)],
        accentIcon = true,
    ) { onPut(K.gridSize, (prefs.gridSize + 1) % 3) }
    TvSettingRow(
        icon = "sort",
        title = t("Sort by"),
        subtitle = t("The order of your videos."),
        valueText = sorts[prefs.sort.coerceIn(0, 3)],
        accentIcon = true,
    ) { onPut(K.sort, (prefs.sort + 1) % 4) }

    TvGroupLabel("restart_alt", t("Reset"))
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

@Composable
private fun TvPlaybackSection(
    prefs: Prefs,
    store: Store,
    firstFocusReq: FocusRequester,
) {
    val scope = rememberCoroutineScope()
    fun <T> onPut(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }

    val skipI = TV_SKIPS.indexOf(prefs.skip).let { if (it < 0) 1 else it }
    val upI = TV_UPS.indexOf(prefs.upSecs).let { if (it < 0) 1 else it }
    val speedI = SPEEDS.indexOf(prefs.speed).let { if (it < 0) 1 else it }
    val holdI = TV_HOLDS.indexOf(prefs.holdSpeed).let { if (it < 0) 1 else it }
    val fits = listOf(t("Fit"), t("Zoom"), t("Stretch"))

    TvGroupLabel("play_arrow", t("Starting a video"))
    TvSettingToggle(
        icon = "play_circle",
        title = t("Autoplay"),
        subtitle = t("Start as soon as a video opens."),
        checked = prefs.autoplay,
        modifier = Modifier.focusRequester(firstFocusReq),
    ) { onPut(K.autoplay, it) }
    TvSettingToggle("skip_next", t("Auto next"), t("Play the next video when one ends. Off: an \"Up next\" countdown appears instead."), prefs.autoNext) { onPut(K.autoNext, it) }
    TvSettingRow(
        icon = "timer",
        title = t("Up next timer"),
        subtitle = t("How long the Up next countdown lasts before the next video plays."),
        valueText = "${TV_UPS[upI]}s",
        accentIcon = true,
    ) { onPut(K.upSecs, TV_UPS[(upI + 1) % TV_UPS.size]) }
    TvSettingToggle("history", t("Resume where you stopped"), t("Continue from your last position."), prefs.resume) { onPut(K.resume, it) }
    TvSettingToggle("tv", t("Keep screen on"), t("The screen stays awake while a video plays."), prefs.wake) { onPut(K.wake, it) }

    TvGroupLabel("tune", t("Controls"))
    TvSettingRow(
        icon = "skip_f:${TV_SKIPS[skipI]}",
        title = t("Skip step"),
        subtitle = t("How far the skip buttons and double-tap jump."),
        valueText = "${TV_SKIPS[skipI]}s",
        accentIcon = true,
    ) { onPut(K.skip, TV_SKIPS[(skipI + 1) % TV_SKIPS.size]) }
    TvSettingRow(
        icon = "speed",
        title = t("Default speed"),
        subtitle = t("The speed every video starts at."),
        valueText = fmtSpeed(SPEEDS[speedI]),
        accentIcon = true,
    ) { onPut(K.speed, SPEEDS[(speedI + 1) % SPEEDS.size]) }
    TvSettingRow(
        icon = "bolt",
        title = t("Hold to speed up"),
        subtitle = t("Press and hold the video to play faster. Let go to go back."),
        valueText = fmtSpeed(TV_HOLDS[holdI]),
        accentIcon = true,
    ) { onPut(K.holdSpeed, TV_HOLDS[(holdI + 1) % TV_HOLDS.size]) }
    TvSettingRow(
        icon = "aspect_ratio",
        title = t("Video fit"),
        subtitle = t("How the picture fills the screen."),
        valueText = fits[prefs.fit.coerceIn(0, 2)],
        accentIcon = true,
    ) { onPut(K.fit, (prefs.fit + 1) % 3) }

    TvGroupLabel("headphones", t("Headphones"))
    TvSettingRow(
        icon = "headphones",
        title = t("If Bluetooth or headphones disconnect"),
        subtitle = t("What the video does when the sound device goes away."),
        valueText = if (prefs.onLost == 1) t("Keep playing") else t("Pause"),
        accentIcon = true,
    ) { onPut(K.onLost, if (prefs.onLost == 1) 0 else 1) }
}

@Composable
private fun TvDeviceSection(
    ctx: Context,
    vol: Int,
    maxVol: Int,
    outs: List<AudioDeviceInfo>,
    firstFocusReq: FocusRequester,
    onSetVol: (Int) -> Unit,
) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val ramMb = remember { totalRamMb(ctx) }
    val hz = remember {
        ((ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager)
            .getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f).roundToInt()
    }
    val dm = ctx.resources.displayMetrics
    val volPct = (vol.toFloat() / maxVol * 100).roundToInt()
    val uniqueOuts = remember(outs) { outs.distinctBy { it.id } }

    TvGroupLabel("volume_up", t("Sound"))
    run {
        var cardFocused by remember { mutableStateOf(false) }
        Row(
            Modifier
                .fillMaxWidth()
                .tvAutoScrollOnFocus(cardFocused)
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
            TvActionPill("−", modifier = Modifier.focusRequester(firstFocusReq), height = 42.dp, autoScroll = false) { onSetVol(vol - 1) }
            TvActionPill("+", height = 42.dp, autoScroll = false) { onSetVol(vol + 1) }
        }
    }
    TvSettingRow(
        icon = if (vol == 0) "volume_off" else "volume_up",
        title = if (vol == 0) t("Unmute") else t("Mute"),
        subtitle = t("Level {0} of {1}", vol, maxVol),
        valueText = "$volPct%",
        accentIcon = vol > 0,
    ) { onSetVol(if (vol == 0) (maxVol / 2).coerceAtLeast(1) else 0) }

    TvGroupLabel("speaker", t("Sound outputs"))
    if (uniqueOuts.isEmpty()) {
        TvSettingInfoRow("speaker", t("Sound outputs"), t("No outputs found."))
    } else {
        uniqueOuts.forEach { d ->
            TvSettingInfoRow(audioIcon(d), deviceLabel(d), audioKind(d))
        }
    }

    TvGroupLabel("info", t("This device"))
    TvSettingInfoRow("tv", t("Model"), "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}")
    TvSettingInfoRow("memory", "Android", t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT))
    if (ramMb > 0) TvSettingInfoRow("memory", "RAM", "$ramMb MB")
    TvSettingInfoRow("screenshot_monitor", t("Screen"), "${dm.widthPixels} × ${dm.heightPixels}")
    TvSettingInfoRow("refresh", t("Refresh rate"), "$hz Hz")
}

@Composable
private fun TvLibrarySection(
    prefs: Prefs,
    all: List<Video>,
    firstFocusReq: FocusRequester,
    onRescan: () -> Unit,
    onToggleBlacklist: (String) -> Unit,
    onShowAll: () -> Unit,
) {
    val folders = remember(all, prefs.blacklist) {
        val found = all.groupBy { it.path }.map { (p, l) -> Triple(p, l.first().folder, l.size) }
        val seen = found.map { it.first }.toSet()
        (found + prefs.blacklist.filter { it !in seen }.map { Triple(it, it.trimEnd('/').substringAfterLast('/'), 0) })
            .sortedWith { x, y -> NaturalOrder.compare(x.second, y.second) }
    }
    val hidden = folders.count { it.first in prefs.blacklist }

    TvGroupLabel("video_library", t("Library"))
    TvSettingRow(
        icon = "refresh",
        title = t("Scan again"),
        subtitle = t("{0} videos found", all.size) + " · " + t("In {0} folders · {1}", folders.size, fmtSize(all.sumOf { it.size })),
        valueText = t("Scan again"),
        accentIcon = true,
        modifier = Modifier.focusRequester(firstFocusReq),
        onClick = onRescan,
    )
    if (hidden > 0) {
        TvSettingRow(
            icon = "folder_open",
            title = t("Show all folders"),
            subtitle = t("{0} folder(s) are hidden from Home, Library and search.", hidden),
            valueText = "$hidden",
            onClick = onShowAll,
        )
    }

    TvGroupLabel("folder", "${t("Folders")} (${folders.size})")
    if (folders.isEmpty()) {
        TvSettingInfoRow("folder", t("Folders"), t("No folders yet. Tap Scan again to find your videos."))
    } else {
        folders.forEach { (path, name, count) ->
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

@Composable
private fun TvDataSection(
    prefs: Prefs,
    all: List<Video>,
    free: Long,
    total: Long,
    appBytes: Long,
    covers: Int,
    firstFocusReq: FocusRequester,
    onConfirm: (String) -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    val used = ((total - free).toFloat() / total).coerceIn(0f, 1f)

    TvGroupLabel("database", t("Device storage"))
    run {
        var focused by remember { mutableStateOf(false) }
        val sc by animateFloatAsState(
            targetValue = if (focused && !lowRam) 1.01f else 1f,
            animationSpec = tween(if (lowRam) 0 else 130),
            label = "tvStorageScale",
        )
        Column(
            Modifier
                .fillMaxWidth()
                .focusRequester(firstFocusReq)
                .tvAutoScrollOnFocus(focused)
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

    TvGroupLabel("cleaning_services", t("Clean up"))
    TvSettingRow(
        icon = "delete_sweep",
        title = t("Clear watch history"),
        subtitle = t("Forget where you stopped in every video."),
        valueText = if (prefs.progress.isNotEmpty()) "${prefs.progress.size}" else t("Off"),
        enabled = prefs.progress.isNotEmpty(),
    ) { onConfirm("history") }
    TvSettingRow(
        icon = "heart_broken",
        title = t("Clear favorites"),
        subtitle = t("Remove the heart from every video."),
        valueText = if (prefs.favs.isNotEmpty()) "${prefs.favs.size}" else t("Off"),
        enabled = prefs.favs.isNotEmpty(),
    ) { onConfirm("favs") }
    TvSettingRow(
        icon = "hide_image",
        title = t("Remove cover images"),
        subtitle = t("Back to the original thumbnails ({0} set).", covers),
        valueText = if (covers > 0) "$covers" else "0",
        enabled = covers > 0,
    ) { onConfirm("covers") }
    TvSettingRow(
        icon = "restart_alt",
        title = t("Reset settings"),
        subtitle = t("Return every option to its default."),
        valueText = t("Reset"),
    ) { onConfirm("reset") }

    TvGroupLabel("warning", t("Danger zone"))
    TvSettingRow(
        icon = "cleaning_services",
        title = t("Clear app data"),
        subtitle = t("Delete everything Pebble keeps on this phone: history, favorites, settings and your profile."),
        valueText = t("Clear all"),
        danger = true,
    ) { onConfirm("all") }
}

@Composable
private fun TvAboutSection(
    ctx: Context,
    checkingUpdate: Boolean,
    firstFocusReq: FocusRequester,
    onCheckUpdate: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    val version = remember { currentVersion(ctx) }
    val pi = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0) } catch (_: Exception) { null } }
    val build = if (pi == null) "?" else if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toString() else @Suppress("DEPRECATION") pi.versionCode.toString()
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    val device = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    val android = "Android " + t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
    val info = "Pebble Player v$version\n${ctx.packageName}\n$device\n$android\nABI: $abi"

    run {
        var focused by remember { mutableStateOf(false) }
        val sc by animateFloatAsState(
            targetValue = if (focused && !lowRam) 1.01f else 1f,
            animationSpec = tween(if (lowRam) 0 else 130),
            label = "tvAboutHeroScale",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .focusRequester(firstFocusReq)
                .tvAutoScrollOnFocus(focused, extraPadDp = 32)
                .graphicsLayer {
                    scaleX = sc
                    scaleY = sc
                }
                .onFocusChanged { focused = it.isFocused || it.hasFocus }
                .focusable()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    accent.copy(
                        alpha = when {
                            focused && tvP.isLight -> 0.18f
                            focused -> 0.28f
                            tvP.isLight -> 0.10f
                            else -> 0.16f
                        },
                    ),
                )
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

    TvGroupLabel("info", t("App info"))
    TvSettingInfoRow("info", t("Version"), t("{0} (build {1})", version, build))
    TvSettingInfoRow("label", t("Package"), ctx.packageName)
    TvSettingInfoRow("memory", "ABI", abi)
    TvSettingInfoRow("settings", t("Requires"), t("Android 10 or newer"))

    TvGroupLabel("sync", t("Updates"))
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

    TvGroupLabel("share", t("Share Pebble Player"))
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

/**
 * Centered solid-background TV accent color picker dialog.
 * Uses a locked uniform grid so tiles never shift or resize on focus, marquee text for long names,
 * center-pivot scrolling, and viewport-safe height clamping for all TV resolutions.
 */
@Composable
private fun TvColorPickerDialog(
    currentAccent: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val activeIdx = ACCENTS.indexOfFirst { it.second == currentAccent }.coerceAtLeast(0)
    val reqs = remember { List(ACCENTS.size) { FocusRequester() } }
    val curName = ACCENTS.firstOrNull { it.second == currentAccent }?.first ?: t("Custom")
    val gridScroll = rememberScrollState()
    val density = LocalDensity.current
    val gridSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(marginPx = with(density) { 20.dp.toPx() })
    }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { reqs[activeIdx].requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (tvP.isLight) 0.45f else 0.72f))
                .padding(horizontal = 36.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            val cols = if (maxWidth < 600.dp) 4 else 5
            val compact = maxHeight < 480.dp
            val tileHeight = if (compact) 78.dp else 88.dp
            val rows = remember(cols) { ACCENTS.withIndex().chunked(cols) }

            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(28.dp))
                    .background(tvP.panel)
                    .border(1.5.dp, accent.copy(alpha = 0.40f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 22.dp, vertical = if (compact) 16.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier
                            .size(if (compact) 40.dp else 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon("palette", null, Modifier.size(22.dp), tint = tvP.focusFg)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            t("Colors"),
                            color = tvP.text,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            curName,
                            color = accent,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.basicMarquee(),
                        )
                    }
                    TvActionPill(t("Close"), "close", height = 42.dp, autoScroll = false, onClick = onDismiss)
                }

                CompositionLocalProvider(LocalBringIntoViewSpec provides gridSpec) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(gridScroll)
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                rowItems.forEach { entry ->
                                    val idx = entry.index
                                    val (name, argb) = entry.value
                                    val sel = currentAccent == argb
                                    var focused by remember { mutableStateOf(false) }
                                    val swatch = Color(argb)
                                    Column(
                                        Modifier
                                            .weight(1f)
                                            .height(tileHeight)
                                            .focusRequester(reqs[idx])
                                            .onFocusChanged { focused = it.isFocused || it.hasFocus }
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                if (focused) tvP.focusBg
                                                else if (sel) swatch.copy(alpha = if (tvP.isLight) 0.14f else 0.22f)
                                                else tvP.card,
                                            )
                                            .tvFocusHalo(
                                                focused = focused,
                                                shape = RoundedCornerShape(18.dp),
                                                accent = if (focused) Color.White else swatch,
                                                idleBorder = if (sel) swatch.copy(alpha = 0.85f) else tvP.cardBorder,
                                                borderWidth = 2.5.dp,
                                            )
                                            .tvClickable { onPick(argb) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                                    ) {
                                        Box(
                                            Modifier
                                                .size(if (compact) 34.dp else 38.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(
                                                    width = if (focused || sel) 2.5.dp else 1.dp,
                                                    color = if (focused || sel) Color.White else Color.White.copy(alpha = 0.4f),
                                                    shape = CircleShape,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (sel) Icon("check", name, Modifier.size(18.dp), tint = Color.White)
                                        }
                                        Text(
                                            name,
                                            color = if (focused) tvP.focusFg else tvP.text,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (sel || focused) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().basicMarquee(),
                                        )
                                    }
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(Modifier.weight(1f).height(tileHeight))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
