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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.style.TextOverflow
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
 * Dedicated Android TV / Google TV settings pane content.
 * Every control is a single, full-width, non-jumping D-pad focusable row so the remote
 * never lands on tiny nested controls or gets disoriented by jumping previews.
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
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (categoryId) {
            "appearance" -> TvAppearanceSection(prefs, store)
            "playback" -> TvPlaybackSection(prefs, store)
            "device" -> TvDeviceSection()
            "library" -> TvLibrarySection(prefs, store, all, onRescan)
            "data" -> TvDataSection(prefs, store, all, onClearAll)
            else -> TvAboutSection()
        }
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
            focused && enabled -> Color.White
            danger -> cs.errorContainer.copy(alpha = 0.22f)
            else -> Color.White.copy(alpha = 0.06f)
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowBg",
    )
    val titleColor by animateColorAsState(
        targetValue = when {
            focused && enabled -> Color(0xFF0E0B18)
            danger -> Color(0xFFFFB4AB)
            else -> Color.White
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowTitle",
    )
    val subColor by animateColorAsState(
        targetValue = when {
            focused && enabled -> Color(0xFF3E3852)
            else -> Color.White.copy(alpha = 0.64f)
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetRowSub",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(
                width = if (focused && enabled) 2.dp else 1.dp,
                color = if (focused && enabled) Color.White else Color.White.copy(alpha = 0.08f),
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
                        focused && enabled -> accent
                        accentIcon || danger -> accent.copy(alpha = 0.24f)
                        else -> Color.White.copy(alpha = 0.1f)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(22.dp),
                tint = when {
                    focused && enabled -> Color.White
                    accentIcon || danger -> accent
                    else -> Color.White.copy(alpha = 0.9f)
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
                        if (focused && enabled) accent.copy(alpha = 0.16f)
                        else Color.White.copy(alpha = 0.12f),
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    valueText,
                    color = if (focused && enabled) accent else Color.White,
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
                tint = if (focused && enabled) Color(0xFF0E0B18) else Color.White.copy(alpha = 0.6f),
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
    val lowRam = LocalLowRam.current
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }

    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.012f else 1f,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetTogScale",
    )
    val bg by animateColorAsState(
        targetValue = if (focused) Color.White else Color.White.copy(alpha = 0.06f),
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvSetTogBg",
    )
    val titleColor = if (focused) Color(0xFF0E0B18) else Color.White
    val subColor = if (focused) Color(0xFF3E3852) else Color.White.copy(alpha = 0.64f)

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
                color = if (focused) Color.White else if (checked) accent.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.08f),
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
                        focused && checked -> accent
                        focused -> Color(0xFFE6E2F0)
                        checked -> accent.copy(alpha = 0.25f)
                        else -> Color.White.copy(alpha = 0.1f)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(22.dp),
                tint = when {
                    focused && checked -> Color.White
                    focused -> Color(0xFF2B253A)
                    checked -> accent
                    else -> Color.White.copy(alpha = 0.78f)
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
                        checked && focused -> accent
                        checked -> accent.copy(alpha = 0.26f)
                        focused -> Color(0xFFE6E2F0)
                        else -> Color.White.copy(alpha = 0.12f)
                    },
                )
                .padding(horizontal = 14.dp, vertical = 7.dp),
        ) {
            Text(
                if (checked) t("On") else t("Off"),
                color = when {
                    checked && focused -> Color.White
                    checked -> accent
                    focused -> Color(0xFF2B253A)
                    else -> Color.White.copy(alpha = 0.75f)
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun TvSettingInfoRow(icon: String, label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(18.dp))
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            label,
            color = Color.White.copy(alpha = 0.68f),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TvAppearanceSection(prefs: Prefs, store: Store) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    fun <T> put(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }

    val tvDetected = remember { isAndroidTv(ctx) }
    val ramMb = remember { totalRamMb(ctx) }
    val lowRamActive = resolveLowRam(ctx, prefs.lowRamMode)
    val tvModes = listOf(t("Auto"), t("On"), t("Off"))
    val themes = listOf(t("System"), t("Light"), t("Dark"))
    val sizes = listOf(t("Compact"), t("Normal"), t("Large"))
    val sorts = listOf(t("Newest"), t("Name"), t("Longest"), t("Largest"))
    var langOpen by remember { mutableStateOf(false) }
    val langIdx = Lang.order.indexOf(prefs.lang)
    val langName = if (langIdx >= 0) Lang.names[langIdx] else t("System default")

    TvGroupLabel("tv", t("TV Mode"))
    TvSettingRow(
        icon = "tv",
        title = t("TV Mode"),
        subtitle = if (tvDetected) t("Android TV detected") + " · " + t("Remote-friendly layout, D-pad focus highlights, and safe overscan margins.")
        else t("Remote-friendly layout, D-pad focus highlights, and safe overscan margins."),
        valueText = tvModes[prefs.tvMode.coerceIn(0, 2)],
        accentIcon = resolveTvMode(ctx, prefs.tvMode),
    ) {
        put(K.tvMode, (prefs.tvMode + 1) % 3)
    }
    TvSettingRow(
        icon = "memory",
        title = t("Low-RAM mode"),
        subtitle = buildString {
            if (ramMb > 0) append("RAM $ramMb MB · ")
            append(if (lowRamActive) t("Low-RAM optimization active") else t("Standard memory profile"))
        },
        valueText = tvModes[prefs.lowRamMode.coerceIn(0, 2)],
        accentIcon = lowRamActive,
    ) {
        put(K.lowRamMode, (prefs.lowRamMode + 1) % 3)
    }

    TvGroupLabel("contrast", t("Theme"))
    TvSettingRow(
        icon = when (prefs.theme) { 1 -> "light_mode"; 2 -> "dark_mode"; else -> "contrast" },
        title = t("Mode"),
        subtitle = t("Follow the phone, or always use light or dark."),
        valueText = themes[prefs.theme.coerceIn(0, 2)],
        accentIcon = true,
    ) {
        put(K.theme, (prefs.theme + 1) % 3)
    }
    TvSettingToggle(
        icon = "dark_mode",
        title = t("Pure black dark mode"),
        subtitle = t("A true black background. Saves battery on OLED screens."),
        checked = prefs.amoled,
    ) { put(K.amoled, it) }

    TvGroupLabel("text_fields", t("Language"))
    TvSettingRow(
        icon = "text_fields",
        title = t("Language"),
        subtitle = t("Choose the app language."),
        valueText = langName,
        accentIcon = true,
        trailingIcon = "chevron_right",
    ) { langOpen = true }

    TvGroupLabel("palette", t("Colors"))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val colorName = ACCENTS.firstOrNull { it.second == prefs.accent }?.first ?: t("Custom")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon("palette", null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(t("Colors"), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(colorName, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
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
                            color = if (focused) Color.White else if (sel) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.2f),
                            shape = CircleShape,
                        )
                        .clickable { put(K.accent, argb) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (sel) Icon("check", name, Modifier.size(22.dp), tint = Color.White)
                }
            }
        }
    }

    TvGroupLabel("grid_view", t("Library look"))
    TvSettingRow(
        icon = "zoom_in",
        title = t("Card size"),
        subtitle = t("How big the video cards are in the grid."),
        valueText = sizes[prefs.gridSize.coerceIn(0, 2)],
        accentIcon = true,
    ) {
        put(K.gridSize, (prefs.gridSize + 1) % 3)
    }
    TvSettingRow(
        icon = "sort",
        title = t("Sort by"),
        subtitle = t("The order of your videos."),
        valueText = sorts[prefs.sort.coerceIn(0, 3)],
        accentIcon = true,
    ) {
        put(K.sort, (prefs.sort + 1) % 4)
    }

    TvGroupLabel("restart_alt", t("Reset"))
    TvSettingRow(
        icon = "restart_alt",
        title = t("Reset appearance"),
        subtitle = t("Theme, colors and library look go back to the defaults."),
        valueText = t("Reset"),
    ) {
        put(K.theme, 0)
        put(K.tabAnim, 0)
        put(K.accent, 0xFFE8502B.toInt())
        put(K.amoled, false)
        put(K.gridSize, 1)
        put(K.sort, 1)
    }

    if (langOpen) {
        LanguageDialog(cur = prefs.lang, onPick = { put(K.lang, it) }, onDismiss = { langOpen = false })
    }
}

@Composable
private fun TvPlaybackSection(prefs: Prefs, store: Store) {
    val scope = rememberCoroutineScope()
    fun <T> put(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }

    val skipI = TV_SKIPS.indexOf(prefs.skip).let { if (it < 0) 1 else it }
    val upI = TV_UPS.indexOf(prefs.upSecs).let { if (it < 0) 1 else it }
    val speedI = SPEEDS.indexOf(prefs.speed).let { if (it < 0) 1 else it }
    val holdI = TV_HOLDS.indexOf(prefs.holdSpeed).let { if (it < 0) 1 else it }
    val fits = listOf(t("Fit"), t("Zoom"), t("Stretch"))

    TvGroupLabel("play_arrow", t("Starting a video"))
    TvSettingToggle("play_circle", t("Autoplay"), t("Start as soon as a video opens."), prefs.autoplay) { put(K.autoplay, it) }
    TvSettingToggle("skip_next", t("Auto next"), t("Play the next video when one ends. Off: an \"Up next\" countdown appears instead."), prefs.autoNext) { put(K.autoNext, it) }
    TvSettingRow(
        icon = "timer",
        title = t("Up next timer"),
        subtitle = t("How long the Up next countdown lasts before the next video plays."),
        valueText = "${TV_UPS[upI]}s",
        accentIcon = true,
    ) { put(K.upSecs, TV_UPS[(upI + 1) % TV_UPS.size]) }
    TvSettingToggle("history", t("Resume where you stopped"), t("Continue from your last position."), prefs.resume) { put(K.resume, it) }
    TvSettingToggle("tv", t("Keep screen on"), t("The screen stays awake while a video plays."), prefs.wake) { put(K.wake, it) }

    TvGroupLabel("tune", t("Controls"))
    TvSettingRow(
        icon = "skip_f:${TV_SKIPS[skipI]}",
        title = t("Skip step"),
        subtitle = t("How far the skip buttons and double-tap jump."),
        valueText = "${TV_SKIPS[skipI]}s",
        accentIcon = true,
    ) { put(K.skip, TV_SKIPS[(skipI + 1) % TV_SKIPS.size]) }
    TvSettingRow(
        icon = "speed",
        title = t("Default speed"),
        subtitle = t("The speed every video starts at."),
        valueText = fmtSpeed(SPEEDS[speedI]),
        accentIcon = true,
    ) { put(K.speed, SPEEDS[(speedI + 1) % SPEEDS.size]) }
    TvSettingRow(
        icon = "bolt",
        title = t("Hold to speed up"),
        subtitle = t("Press and hold the video to play faster. Let go to go back."),
        valueText = fmtSpeed(TV_HOLDS[holdI]),
        accentIcon = true,
    ) { put(K.holdSpeed, TV_HOLDS[(holdI + 1) % TV_HOLDS.size]) }
    TvSettingRow(
        icon = "aspect_ratio",
        title = t("Video fit"),
        subtitle = t("How the picture fills the screen."),
        valueText = fits[prefs.fit.coerceIn(0, 2)],
        accentIcon = true,
    ) { put(K.fit, (prefs.fit + 1) % 3) }

    TvGroupLabel("headphones", t("Headphones"))
    TvSettingRow(
        icon = "headphones",
        title = t("If Bluetooth or headphones disconnect"),
        subtitle = t("What the video does when the sound device goes away."),
        valueText = if (prefs.onLost == 1) t("Keep playing") else t("Pause"),
        accentIcon = true,
    ) { put(K.onLost, if (prefs.onLost == 1) 0 else 1) }
}

@Composable
private fun TvDeviceSection() {
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    val outs = remember(vol) { listOutputs(am) }
    val ramMb = remember { totalRamMb(ctx) }
    val hz = remember {
        ((ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager)
            .getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f).roundToInt()
    }
    val dm = ctx.resources.displayMetrics
    val volPct = (vol.toFloat() / maxVol * 100).roundToInt()

    fun setVol(next: Int) {
        val clamped = next.coerceIn(0, maxVol)
        vol = clamped
        am.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
    }

    TvGroupLabel("volume_up", t("Sound"))
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(if (vol == 0) "volume_off" else "volume_up", null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${t("Media volume")} · $volPct%", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(
                progress = { vol.toFloat() / maxVol },
                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.White.copy(alpha = 0.16f),
                drawStopIndicator = {},
            )
        }
        TvActionPill("−", height = 42.dp) { setVol(vol - 1) }
        TvActionPill("+", height = 42.dp) { setVol(vol + 1) }
    }
    TvSettingRow(
        icon = if (vol == 0) "volume_off" else "volume_up",
        title = if (vol == 0) t("Unmute") else t("Mute"),
        subtitle = t("Level {0} of {1}", vol, maxVol),
        valueText = "$volPct%",
        accentIcon = vol > 0,
    ) { setVol(if (vol == 0) (maxVol / 2).coerceAtLeast(1) else 0) }

    TvGroupLabel("speaker", t("Sound outputs"))
    if (outs.isEmpty()) {
        TvSettingInfoRow("speaker", t("Sound outputs"), t("No outputs found."))
    } else {
        outs.distinctBy { it.id }.forEach { d: AudioDeviceInfo ->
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
private fun TvLibrarySection(prefs: Prefs, store: Store, all: List<Video>, onRescan: () -> Unit) {
    val scope = rememberCoroutineScope()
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
        onClick = onRescan,
    )
    if (hidden > 0) {
        TvSettingRow(
            icon = "folder_open",
            title = t("Show all folders"),
            subtitle = t("{0} folder(s) are hidden from Home, Library and search.", hidden),
            valueText = "$hidden",
        ) {
            scope.launch { prefs.blacklist.toList().forEach { store.toggleBlacklist(it) } }
        }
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
            ) { scope.launch { store.toggleBlacklist(path) } }
        }
    }
}

@Composable
private fun TvDataSection(prefs: Prefs, store: Store, all: List<Video>, onClearAll: () -> Unit) {
    val ctx = LocalContext.current
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val coverVer = ThumbCache.ver.intValue
    var appBytes by remember { mutableLongStateOf(0L) }
    var free by remember { mutableLongStateOf(0L) }
    var total by remember { mutableLongStateOf(1L) }
    var covers by remember { mutableIntStateOf(0) }
    var confirmAction by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(coverVer, prefs.progress.size, prefs.favs.size) {
        withContext(Dispatchers.IO) {
            val st = StatFs(Environment.getDataDirectory().path)
            free = st.availableBytes
            total = st.totalBytes.coerceAtLeast(1L)
            appBytes = listOf(ctx.filesDir, ctx.cacheDir).sumOf { d -> d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            covers = app.media.coverFile(0L).parentFile?.listFiles()?.size ?: 0
        }
    }
    val used = ((total - free).toFloat() / total).coerceIn(0f, 1f)

    TvGroupLabel("database", t("Device storage"))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon("database", null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(t("{0} free of {1}", fmtSize(free), fmtSize(total)), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(fmtSize(appBytes), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
        }
        LinearProgressIndicator(
            progress = { used },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.White.copy(alpha = 0.14f),
            drawStopIndicator = {},
        )
        Text(
            "${t("In history")}: ${prefs.progress.size} · ${t("Favorites")}: ${prefs.favs.size} · ${t("Videos")}: ${all.size}",
            color = Color.White.copy(alpha = 0.65f),
            style = MaterialTheme.typography.bodySmall,
        )
    }

    TvGroupLabel("cleaning_services", t("Clean up"))
    TvSettingRow(
        icon = "delete_sweep",
        title = t("Clear watch history"),
        subtitle = t("Forget where you stopped in every video."),
        valueText = if (prefs.progress.isNotEmpty()) "${prefs.progress.size}" else t("Off"),
        enabled = prefs.progress.isNotEmpty(),
    ) { confirmAction = "history" }
    TvSettingRow(
        icon = "heart_broken",
        title = t("Clear favorites"),
        subtitle = t("Remove the heart from every video."),
        valueText = if (prefs.favs.isNotEmpty()) "${prefs.favs.size}" else t("Off"),
        enabled = prefs.favs.isNotEmpty(),
    ) { confirmAction = "favs" }
    TvSettingRow(
        icon = "hide_image",
        title = t("Remove cover images"),
        subtitle = t("Back to the original thumbnails ({0} set).", covers),
        valueText = if (covers > 0) "$covers" else "0",
        enabled = covers > 0,
    ) { confirmAction = "covers" }
    TvSettingRow(
        icon = "restart_alt",
        title = t("Reset settings"),
        subtitle = t("Return every option to its default."),
        valueText = t("Reset"),
    ) { confirmAction = "reset" }

    TvGroupLabel("warning", t("Danger zone"))
    TvSettingRow(
        icon = "cleaning_services",
        title = t("Clear app data"),
        subtitle = t("Delete everything Pebble keeps on this phone: history, favorites, settings and your profile."),
        valueText = t("Clear all"),
        danger = true,
    ) { confirmAction = "all" }

    confirmAction?.let { act ->
        val (title, body, onYes) = when (act) {
            "history" -> Triple(t("Clear watch history"), t("Forget where you stopped in every video.")) { scope.launch { store.clearHistory() } }
            "favs" -> Triple(t("Clear favorites"), t("Remove the heart from every video.")) { scope.launch { store.clearFavs() } }
            "covers" -> Triple(t("Remove cover images"), t("Back to the original thumbnails ({0} set).", covers)) {
                app.media.coverFile(0L).parentFile?.listFiles()?.forEach { it.delete() }
                ThumbCache.clear()
                ThumbCache.ver.intValue++
            }
            "reset" -> Triple(t("Reset settings"), t("Return every option to its default.")) { scope.launch { store.resetSettings() } }
            else -> Triple(t("Clear app data"), t("Delete everything Pebble keeps on this phone: history, favorites, settings and your profile.")) { onClearAll() }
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
private fun TvAboutSection() {
    val ctx = LocalContext.current
    val version = currentVersion(ctx)
    val pi = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0) } catch (_: Exception) { null } }
    val build = if (pi == null) "?" else if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toString() else @Suppress("DEPRECATION") pi.versionCode.toString()
    val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    val device = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    val android = "Android " + t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT)
    val info = "Pebble Player v$version\n${ctx.packageName}\n$device\n$android\nABI: $abi"

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        StaticMark(62.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Pebble Player", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "v$version · ${t("Android 10 or newer")}",
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                t("A calm, fast video player built with Material 3 Expressive."),
                color = Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }

    TvGroupLabel("info", t("App info"))
    TvSettingInfoRow("info", t("Version"), t("{0} (build {1})", version, build))
    TvSettingInfoRow("label", t("Package"), ctx.packageName)
    TvSettingInfoRow("memory", "ABI", abi)
    TvSettingInfoRow("settings", t("Requires"), t("Android 10 or newer"))

    TvGroupLabel("sync", t("Updates"))
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(20.dp))
            .padding(14.dp),
    ) {
        UpdateRow()
    }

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
