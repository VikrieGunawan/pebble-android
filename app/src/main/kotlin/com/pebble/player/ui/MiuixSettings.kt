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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgress
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Favorites
import top.yukonga.miuix.kmp.icon.extended.Folder
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.ListView
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Phone
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.icon.extended.Recent
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Reset
import top.yukonga.miuix.kmp.icon.extended.RotateLeft
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Share
import top.yukonga.miuix.kmp.icon.extended.Sort
import top.yukonga.miuix.kmp.icon.extended.Theme
import top.yukonga.miuix.kmp.icon.extended.Timer
import top.yukonga.miuix.kmp.icon.extended.Translate
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.icon.extended.VolumeOff
import top.yukonga.miuix.kmp.icon.extended.VolumeUp
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference as MiuixDropdownPreference
import top.yukonga.miuix.kmp.preference.SliderPreference as MiuixSliderPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as MiuixSwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

private const val PEBBLE_REPO = "https://github.com/VikrieGunawan/pebble-android"

private data class MiuixCat(
    val id: String,
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val sub: String,
)

@Composable
private fun MiuixIconBadge(icon: ImageVector, tint: Color) {
    Box(
        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        MiuixIcon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = tint)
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
    onBack: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf<String?>(null) }
    val mc = MiuixTheme.colorScheme
    val cats = listOf(
        MiuixCat("playback", MiuixIcons.Play, Color(0xFF3482FF), t("Playback"), t("Autoplay, skipping and controls")),
        MiuixCat("appearance", MiuixIcons.Theme, Color(0xFF9C5CFF), t("Appearance"), t("Theme, colors and layout")),
        MiuixCat("device", MiuixIcons.Phone, Color(0xFF18A979), t("Device"), t("Brightness, volume and Bluetooth")),
        MiuixCat("library", MiuixIcons.Folder, Color(0xFFFF8A00), t("Library"), t("Scanning and hidden folders")),
        MiuixCat("data", MiuixIcons.Layers, Color(0xFFE84A5F), t("Data"), t("History, favorites and reset")),
        MiuixCat("about", MiuixIcons.Info, Color(0xFF5C7AEA), t("About"), "Pebble Player"),
    )
    val cur = cats.firstOrNull { it.id == page }
    val hubScroll = rememberScrollState()

    PredictiveBack(page != null, { page = null }) {
        Column(Modifier.fillMaxSize().background(mc.background)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiuixIconButton(onClick = { if (page != null) page = null else onBack() }) {
                    MiuixIcon(MiuixIcons.Back, contentDescription = t("Back"), tint = mc.onSurface)
                }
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

            AnimatedContent(
                targetState = page,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "miuixSetPage",
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { p ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(if (p == null) hubScroll else rememberScrollState()).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (p) {
                        null -> {
                            val shown = cats.filter {
                                query.isBlank() || it.title.contains(query, true) || it.sub.contains(query, true)
                            }
                            if (shown.isEmpty() && query.isNotBlank()) {
                                MiuixCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        MiuixText(t("No results"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                                        MiuixText(t("Try another word."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                                    }
                                }
                            } else {
                                MiuixSmallTitle(t("Settings").uppercase())
                                MiuixCard(Modifier.fillMaxWidth()) {
                                    shown.forEachIndexed { idx, c ->
                                        MiuixArrowPreference(
                                            title = c.title,
                                            summary = c.sub,
                                            startAction = { MiuixIconBadge(c.icon, c.tint) },
                                            onClick = { page = c.id },
                                        )
                                        if (idx < shown.lastIndex) MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
                                    }
                                }
                            }

                            MiuixSmallTitle(t("UI Style").uppercase())
                            MiuixCard(Modifier.fillMaxWidth()) {
                                MiuixDropdownPreference(
                                    items = listOf("Material 3", "MIUIX"),
                                    selectedIndex = prefs.uiStyle.coerceIn(0, 1),
                                    title = t("UI Style"),
                                    summary = if (prefs.uiStyle == 1) t("HyperOS-inspired interface") else t("Material 3 Expressive"),
                                    startAction = { MiuixIconBadge(MiuixIcons.Layers, mc.primary) },
                                    onSelectedIndexChange = { idx ->
                                        scope.launch { store.put(K.uiStyle, idx) }
                                    },
                                )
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
    val dynOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val useDyn = dynOk && prefs.dynamic
    var langOpen by remember { mutableStateOf(false) }
    val langIdx = Lang.order.indexOf(prefs.lang)
    val langName = if (langIdx >= 0) Lang.names[langIdx] else t("System default")

    MiuixSmallTitle(t("UI Style").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixDropdownPreference(
            items = listOf("Material 3", "MIUIX"),
            selectedIndex = prefs.uiStyle.coerceIn(0, 1),
            title = t("UI Style"),
            summary = if (prefs.uiStyle == 1) t("HyperOS-inspired interface") else t("Material 3 Expressive"),
            startAction = { MiuixIconBadge(MiuixIcons.Layers, Color(0xFF3482FF)) },
            onSelectedIndexChange = { put(K.uiStyle, it) },
        )
    }

    MiuixSmallTitle(t("Theme").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixDropdownPreference(
            items = listOf(t("System"), t("Light"), t("Dark")),
            selectedIndex = prefs.theme.coerceIn(0, 2),
            title = t("Mode"),
            summary = t("Follow the phone, or always use light or dark."),
            startAction = { MiuixIconBadge(MiuixIcons.Theme, Color(0xFF9C5CFF)) },
            onSelectedIndexChange = { put(K.theme, it) },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.amoled,
            onCheckedChange = { put(K.amoled, it) },
            title = t("Pure black dark mode"),
            summary = t("A true black background. Saves battery on OLED screens."),
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = listOf(t("Fade"), t("Slide")),
            selectedIndex = prefs.tabAnim.coerceIn(0, 1),
            title = t("Tab animation"),
            summary = t("How the screen changes when you switch tabs."),
            onSelectedIndexChange = { put(K.tabAnim, it) },
        )
    }

    MiuixSmallTitle(t("Language").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("Language"),
            summary = t("Choose the app language."),
            startAction = { MiuixIconBadge(MiuixIcons.Translate, Color(0xFF18A979)) },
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
            )
        }
        if (!useDyn) {
            if (dynOk) MiuixDivider(Modifier.padding(horizontal = 16.dp))
            FlowRow(
                Modifier.fillMaxWidth().padding(14.dp),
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
                        if (sel) MiuixIcon(MiuixIcons.Ok, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    }
                }
            }
        }
    }

    MiuixSmallTitle(t("Library look").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixDropdownPreference(
            items = listOf(t("Grid"), t("List")),
            selectedIndex = prefs.layout.coerceIn(0, 1),
            title = t("Layout"),
            summary = t("Cards in a grid, or one video per row."),
            startAction = { MiuixIconBadge(if (prefs.layout == 0) MiuixIcons.GridView else MiuixIcons.ListView, Color(0xFFFF8A00)) },
            onSelectedIndexChange = { put(K.layout, it) },
        )
        if (prefs.layout == 0 && !isPhoneScreen()) {
            MiuixDivider(Modifier.padding(horizontal = 16.dp))
            MiuixDropdownPreference(
                items = listOf(t("Compact"), t("Normal"), t("Large")),
                selectedIndex = prefs.gridSize.coerceIn(0, 2),
                title = t("Card size"),
                summary = t("How big the video cards are in the grid."),
                onSelectedIndexChange = { put(K.gridSize, it) },
            )
        }
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = listOf(t("Newest"), t("Name"), t("Longest"), t("Largest")),
            selectedIndex = prefs.sort.coerceIn(0, 3),
            title = t("Sort by"),
            summary = t("The order of your videos."),
            startAction = { MiuixIconBadge(MiuixIcons.Sort, Color(0xFF5C7AEA)) },
            onSelectedIndexChange = { put(K.sort, it) },
        )
    }

    MiuixSmallTitle(t("Reset").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("Reset appearance"),
            summary = t("Theme, colors and library look go back to the defaults."),
            startAction = { MiuixIconBadge(MiuixIcons.Reset, Color(0xFFE84A5F)) },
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
    fun <T> put(k: Preferences.Key<T>, v: T) { scope.launch { store.put(k, v) } }
    val skips = listOf(5, 10, 15, 30)
    val ups = listOf(5, 10, 15, 30)
    val holds = listOf(1.5f, 2f, 2.5f, 3f)
    val holdLabels = listOf("1.5x", "2x", "2.5x", "3x")
    val speedLabels = listOf("0.5x", "1x", "1.25x", "1.5x", "2x")
    val fits = listOf(t("Fit"), t("Zoom"), t("Stretch"))

    MiuixSmallTitle(t("Starting a video").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixSwitchPreference(
            checked = prefs.autoplay,
            onCheckedChange = { put(K.autoplay, it) },
            title = t("Autoplay"),
            summary = t("Start as soon as a video opens."),
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.autoNext,
            onCheckedChange = { put(K.autoNext, it) },
            title = t("Auto next"),
            summary = t("Play the next video when one ends."),
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = ups.map { "${it}s" },
            selectedIndex = ups.indexOf(prefs.upSecs).let { if (it < 0) 1 else it },
            title = t("Up next timer"),
            summary = t("How long the Up next countdown lasts before the next video plays."),
            onSelectedIndexChange = { put(K.upSecs, ups[it]) },
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.resume,
            onCheckedChange = { put(K.resume, it) },
            title = t("Resume where you stopped"),
            summary = t("Continue from your last position."),
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.wake,
            onCheckedChange = { put(K.wake, it) },
            title = t("Keep screen on"),
            summary = t("The screen stays awake while a video plays."),
        )
    }

    MiuixSmallTitle(t("Leaving the app").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixSwitchPreference(
            checked = prefs.autoPip,
            onCheckedChange = { put(K.autoPip, it) },
            title = t("Auto picture-in-picture"),
            summary = t("A playing video becomes a floating window when you leave the app."),
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixSwitchPreference(
            checked = prefs.bgPlay,
            onCheckedChange = { put(K.bgPlay, it) },
            title = t("Keep playing when screen is off"),
            summary = t("The video keeps playing after the screen turns off. If off, it pauses."),
        )
    }

    MiuixSmallTitle(t("Controls").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixDropdownPreference(
            items = skips.map { "${it}s" },
            selectedIndex = skips.indexOf(prefs.skip).let { if (it < 0) 1 else it },
            title = t("Skip step"),
            summary = t("How far the skip buttons and double-tap jump."),
            onSelectedIndexChange = { put(K.skip, skips[it]) },
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = speedLabels,
            selectedIndex = SPEEDS.indexOf(prefs.speed).let { if (it < 0) 1 else it },
            title = t("Default speed"),
            summary = t("The speed every video starts at."),
            onSelectedIndexChange = { put(K.speed, SPEEDS[it]) },
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = holdLabels,
            selectedIndex = holds.indexOf(prefs.holdSpeed).let { if (it < 0) 1 else it },
            title = t("Hold to speed up"),
            summary = t("Press and hold the video to play faster. Let go to go back."),
            onSelectedIndexChange = { put(K.holdSpeed, holds[it]) },
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = fits,
            selectedIndex = prefs.fit.coerceIn(0, 2),
            title = t("Video fit"),
            summary = t("How the picture fills the screen."),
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
        )
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixDropdownPreference(
            items = listOf(t("Auto"), t("Portrait"), t("Landscape")),
            selectedIndex = prefs.orient.coerceIn(0, 2),
            title = t("Screen rotation"),
            summary = t("Lock the player to one direction, or let it follow the phone."),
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
            onSelectedIndexChange = { put(K.onLost, it) },
        )
    }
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
            MiuixText("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = mc.onSurface)
            MiuixText("Android ${Build.VERSION.RELEASE} · $hz Hz", fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
            MiuixLinearProgress(progress = (batLevel / 100f).coerceIn(0.02f, 1f), modifier = Modifier.fillMaxWidth())
            MiuixText(
                if (batLevel < 0) t("Battery level unavailable") else t("Battery {0}%", batLevel) + if (charging) " · Charging" else "",
                fontSize = 12.sp,
                color = mc.onSurfaceVariantSummary,
            )
        }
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
            startAction = { MiuixIconBadge(if (vol <= 0f) MiuixIcons.VolumeOff else MiuixIcons.VolumeUp, Color(0xFF3482FF)) },
        )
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
            )
            MiuixDivider(Modifier.padding(horizontal = 16.dp))
            MiuixSwitchPreference(
                checked = auto,
                onCheckedChange = { setAuto(it) },
                title = t("Adaptive brightness"),
                summary = t("Let the phone match the light around you."),
            )
        } else {
            MiuixArrowPreference(
                title = t("Brightness"),
                summary = t("Allow Pebble to change system settings to control brightness."),
                onClick = { wl.launch(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))) },
            )
        }
    }

    MiuixSmallTitle(t("This device").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(title = t("Model"), summary = Build.MODEL, onClick = {})
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixArrowPreference(title = "Android", summary = t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT), onClick = {})
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixArrowPreference(title = t("Screen"), summary = "${dm.widthPixels} × ${dm.heightPixels} · $hz Hz", onClick = {})
    }
}

@Composable
private fun MiuixLibraryPage(prefs: Prefs, store: Store, all: List<Video>, onRescan: () -> Unit) {
    val scope = rememberCoroutineScope()
    val mc = MiuixTheme.colorScheme
    var q by remember { mutableStateOf("") }
    val folders = remember(all, prefs.blacklist) {
        val found = all.groupBy { it.path }.map { (p, l) -> Triple(p, l.first().folder, l.size) }
        val seen = found.map { it.first }.toSet()
        (found + prefs.blacklist.filter { it !in seen }.map { Triple(it, it.trimEnd('/').substringAfterLast('/'), 0) })
            .sortedWith { x, y -> NaturalOrder.compare(x.second, y.second) }
    }
    val list = folders.filter { q.isBlank() || it.second.contains(q, true) || it.first.contains(q, true) }

    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("{0} videos found", all.size),
            summary = t("In {0} folders · {1}", folders.size, fmtSize(all.sumOf { it.size })),
            startAction = { MiuixIconBadge(MiuixIcons.Refresh, Color(0xFFFF8A00)) },
            endActions = {
                MiuixText(t("Scan again"), fontSize = 13.sp, color = mc.primary, fontWeight = FontWeight.Medium)
            },
            onClick = onRescan,
        )
    }

    if (folders.size > 6) {
        MiuixTextField(
            value = q,
            onValueChange = { q = it },
            label = t("Search folders"),
            singleLine = true,
            leadingIcon = { MiuixIcon(MiuixIcons.Search, contentDescription = null, modifier = Modifier.padding(start = 12.dp).size(18.dp), tint = mc.onSurfaceVariantActions) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    MiuixSmallTitle(t("Folders").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        if (list.isEmpty()) {
            MiuixText(t("No folders yet. Tap Scan again to find your videos."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary, modifier = Modifier.padding(16.dp))
        } else {
            list.forEachIndexed { idx, (path, name, count) ->
                val off = path in prefs.blacklist
                MiuixSwitchPreference(
                    checked = !off,
                    onCheckedChange = { scope.launch { store.toggleBlacklist(path) } },
                    title = name.ifBlank { t("Videos") },
                    summary = if (off) t("Hidden from your library") else videoCount(count),
                )
                if (idx < list.lastIndex) MiuixDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }

    if (prefs.blacklist.isNotEmpty()) {
        MiuixTextButton(
            text = t("Show all folders"),
            onClick = { scope.launch { prefs.blacklist.toList().forEach { store.toggleBlacklist(it) } } },
            colors = MiuixButtonDefaults.textButtonColorsPrimary(),
            modifier = Modifier.fillMaxWidth(),
        )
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
            MiuixText(t("Device storage"), fontWeight = FontWeight.Bold, color = mc.onSurface)
            MiuixText(t("{0} free of {1}", fmtSize(free), fmtSize(total)), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
            MiuixLinearProgress(progress = used, modifier = Modifier.fillMaxWidth())
            MiuixText(t("Pebble keeps {0} on this phone", fmtSize(appBytes)), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
        }
    }

    MiuixSmallTitle(t("Clean up").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixConfirmRow(t("Clear watch history"), t("Forget where you stopped in every video."), prefs.progress.isNotEmpty()) { scope.launch { store.clearHistory() } }
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixConfirmRow(t("Clear favorites"), t("Remove the heart from every video."), prefs.favs.isNotEmpty()) { scope.launch { store.clearFavs() } }
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixConfirmRow(t("Remove cover images"), t("Back to the original thumbnails ({0} set).", covers), covers > 0) {
            app.media.coverFile(0L).parentFile?.listFiles()?.forEach { it.delete() }
            ThumbCache.clear()
            ThumbCache.ver.intValue++
        }
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixConfirmRow(t("Reset settings"), t("Return every option to its default."), true) { scope.launch { store.resetSettings() } }
    }

    MiuixSmallTitle(t("Danger zone").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixConfirmRow(
            t("Clear app data"),
            t("Delete everything Pebble keeps on this phone: history, favorites, settings and your profile."),
            true,
            danger = true,
            onConfirm = onClearAll,
        )
    }
}

@Composable
private fun MiuixConfirmRow(title: String, summary: String, enabled: Boolean, danger: Boolean = false, onConfirm: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    val mc = MiuixTheme.colorScheme
    LaunchedEffect(armed) { if (armed) { delay(3000); armed = false } }
    MiuixArrowPreference(
        title = if (armed) t("Tap again to confirm") else title,
        summary = summary,
        enabled = enabled,
        endActions = {
            if (armed || danger) {
                MiuixText(
                    if (armed) t("Confirm") else t("Clear"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (danger || armed) mc.error else mc.primary,
                )
            }
        },
        onClick = {
            if (armed) { armed = false; onConfirm() } else armed = true
        },
    )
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
            Box(Modifier.clip(CircleShape).background(mc.primary).padding(horizontal = 12.dp, vertical = 4.dp)) {
                MiuixText("v$version", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = mc.onPrimary)
            }
            MiuixText("MIUIX · HyperOS UI", fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
        }
    }

    MiuixCard(Modifier.fillMaxWidth()) { UpdateRow() }

    MiuixSmallTitle(t("App info").uppercase())
    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(title = t("Version"), summary = t("{0} (build {1})", version, build), onClick = {})
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixArrowPreference(title = t("Package"), summary = ctx.packageName, onClick = {})
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixArrowPreference(title = t("Last updated"), summary = updated, onClick = {})
        MiuixDivider(Modifier.padding(horizontal = 16.dp))
        MiuixArrowPreference(title = t("Requires"), summary = t("Android 10 or newer"), onClick = {})
    }

    MiuixCard(Modifier.fillMaxWidth()) {
        MiuixArrowPreference(
            title = t("Copy app info"),
            startAction = { MiuixIconBadge(MiuixIcons.Copy, Color(0xFF3482FF)) },
            onClick = {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Pebble Player", info))
                pebbleToast(ctx, t("Copied"))
            },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(
            title = t("Share Pebble Player"),
            startAction = { MiuixIconBadge(MiuixIcons.Share, Color(0xFF18A979)) },
            onClick = {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Pebble Player – a calm, fast video player\n$PEBBLE_REPO")
                ctx.startActivity(Intent.createChooser(send, t("Share Pebble Player")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            },
        )
        MiuixDivider(Modifier.padding(start = 60.dp, end = 16.dp))
        MiuixArrowPreference(
            title = t("Source code on GitHub"),
            startAction = { MiuixIconBadge(MiuixIcons.Info, Color(0xFF5C7AEA)) },
            onClick = {
                try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PEBBLE_REPO)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Exception) { pebbleToast(ctx, t("No browser found")) }
            },
        )
    }
}
