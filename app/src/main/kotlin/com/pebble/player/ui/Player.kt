package com.pebble.player.ui

import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.Spring
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.media3.common.text.Cue
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.isActive
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.text.CueGroup
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.pebble.player.data.K
import com.pebble.player.data.Prefs
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val GLASS = Color(0xE0181330)
internal val SOFT = Color(0x1FFFFFFF)

/** Player colors: light ink on dark glass in dark mode, dark ink on light glass in light mode. Set by PlayerScreen. */
internal var PLIGHT by mutableStateOf(false)
private val INK = Color(0xFF1B1730)
internal val pFg: Color get() = if (PLIGHT) INK else Color.White
internal val pFg2: Color get() = if (PLIGHT) INK.copy(alpha = 0.7f) else Color(0xB3FFFFFF)
internal val pFg3: Color get() = if (PLIGHT) INK.copy(alpha = 0.55f) else Color(0x99FFFFFF)
internal val pSoft: Color get() = if (PLIGHT) Color(0x14000000) else SOFT
internal val pSoft2: Color get() = if (PLIGHT) Color(0x1F000000) else Color(0x33FFFFFF)
internal val pRim: Color get() = if (PLIGHT) Color(0x22000000) else Color(0x22FFFFFF)
internal val pGlass: Color get() = if (PLIGHT) Color(0xE6FFFFFF) else Color(0xB8140F28)
internal val pPanel: Color get() = if (PLIGHT) Color(0xF5FFFFFF) else GLASS
internal val pDialog: Color get() = if (PLIGHT) Color(0xF7FFFFFF) else Color(0xF2181330)
internal val pTrack: Color get() = if (PLIGHT) Color(0x331B1730) else Color(0x40FFFFFF)
internal val pScrim: Color get() = if (PLIGHT) Color(0xCCFFFFFF) else Color(0xCC000000)
internal val RATIOS get() = listOf(0f to t("Auto"), (16f / 9f) to "16:9", (4f / 3f) to "4:3", (21f / 9f) to "21:9", 1f to "1:1", (9f / 16f) to "9:16")
internal val PRESETS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 2.5f, 3f)
internal val FITS get() = listOf(t("Fit"), t("Crop"), t("Stretch"), t("Width"))
internal val ORIENTS get() = listOf(t("Auto"), t("Portrait"), t("Landscape"))

internal fun fmtSpeed(v: Float): String = String.format(java.util.Locale.US, "%.2f", v).trimEnd('0').trimEnd('.') + "×"

internal fun trackLabel(f: Format, i: Int, kind: String): String =
    f.label ?: f.language?.takeIf { it != "und" }?.let { java.util.Locale.forLanguageTag(it).getDisplayLanguage(appLocale()).replaceFirstChar { c -> c.uppercase() }.ifBlank { it } } ?: "$kind ${i + 1}"

internal tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

internal fun deviceLabel(d: AudioDeviceInfo): String = when (d.type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> t("Phone speaker")
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> t("Phone earpiece")
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> t("Wired headphones")
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> d.productName.toString().ifBlank { t("USB audio") }
    AudioDeviceInfo.TYPE_HDMI -> "HDMI"
    else -> d.productName.toString().ifBlank { t("Bluetooth audio") }
}

private fun isSsa(f: Format) = f.sampleMimeType == MimeTypes.TEXT_SSA || f.codecs == MimeTypes.TEXT_SSA || f.sampleMimeType?.contains("ssa", true) == true

internal fun listOutputs(am: AudioManager): List<AudioDeviceInfo> {
    val all = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {
        isBt(it) || it.type in listOf(
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_HDMI,
        )
    }
    // one Bluetooth headset shows up once per profile (A2DP, SCO, LE): keep a single entry per device, preferring A2DP
    fun key(d: AudioDeviceInfo) = d.productName.toString().ifBlank { d.address }
    val pick = all.filter { isBt(it) }.groupBy { key(it) }.mapValues { (_, l) -> l.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP } ?: l.first() }
    return all.filter { !isBt(it) || pick[key(it)] === it }
}

/** MainActivity.onUserLeaveHint calls this while a player is open. */
object PipHook { var enter: (() -> Unit)? = null }

@Composable
fun PlayerScreen(video: Video, queue: List<Video>, prefs: Prefs, store: Store, onClose: () -> Unit, onSelect: (Video) -> Unit) {
    PLIGHT = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val isTv = LocalTvMode.current
    val isLowRam = LocalLowRam.current
    val ctx = LocalContext.current
    val hasPip = remember(ctx) { ctx.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE) }
    val act = remember { ctx.activity() }
    // floating window (picture-in-picture): subtitles must shrink or they cover the picture
    var inPip by remember { mutableStateOf(act?.isInPictureInPictureMode == true) }
    DisposableEffect(act) {
        val ca = act as? androidx.activity.ComponentActivity
        val l = androidx.core.util.Consumer<androidx.core.app.PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        ca?.addOnPictureInPictureModeChangedListener(l)
        onDispose { ca?.removeOnPictureInPictureModeChangedListener(l) }
    }
    val scope = rememberCoroutineScope()
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val uriStr = video.uri.toString()
    var repMode by remember { mutableIntStateOf(0) } // 0 off, 1 repeat one, 2 repeat all (the queue wraps around, previous / next always on)
    val idx = queue.indexOfFirst { it.id == video.id }
    val wrap = repMode == 2 && idx >= 0 && queue.size > 1
    val prev = queue.getOrNull(idx - 1).takeIf { idx > 0 } ?: queue.lastOrNull().takeIf { wrap }
    val next = queue.getOrNull(idx + 1).takeIf { idx >= 0 } ?: queue.firstOrNull().takeIf { wrap }
    val curPrefs by rememberUpdatedState(prefs)
    val curNext by rememberUpdatedState(next)
    val curSelect by rememberUpdatedState(onSelect)
    val curQueue by rememberUpdatedState(queue)
    val curId = video.id

    // what you set up for this video (subtitle file, subtitle style) is remembered and restored next time
    val saved = remember(video.id) { runCatching { org.json.JSONObject(prefs.vset).optJSONObject(uriStr) }.getOrNull() }
    var subUri by remember(video.id) {
        mutableStateOf<Uri?>(saved?.optString("uri")?.takeIf { it.isNotEmpty() }?.let { Uri.parse(it) }?.takeIf { java.io.File(it.path ?: "").exists() })
    }
    var subName by remember(video.id) { mutableStateOf(if (subUri != null) saved?.optString("name") ?: "" else "") }
    var subs by remember(video.id) { mutableStateOf(saved?.optBoolean("on", true) ?: true) }

    var autoNext by remember { mutableStateOf(prefs.autoNext) }
    var shuffle by remember { mutableStateOf(false) }
    var ratio by remember { mutableFloatStateOf(0f) }
    var subSize by remember(video.id) { mutableIntStateOf(saved?.optInt("size", 1) ?: 1) }
    var subBg by remember(video.id) { mutableIntStateOf(saved?.optInt("bg", 1) ?: 1) }
    val savedStr = remember(video.id) { arrayOf(saved?.toString()) }
    LaunchedEffect(video.id, subUri, subName, subs, subSize, subBg) {
        val o = if (subUri == null && subs && subSize == 1 && subBg == 1) null
        else org.json.JSONObject().put("uri", subUri?.toString() ?: "").put("name", subName).put("on", subs).put("size", subSize).put("bg", subBg)
        if (o?.toString() != savedStr[0]) { savedStr[0] = o?.toString(); store.saveVset(uriStr, o) }
    }
    var boost by remember { mutableIntStateOf(0) }
    var muted by remember { mutableStateOf(false) }
    var sleepEnd by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(0L) }
    var panel by remember { mutableStateOf<String?>(null) }
    var lastPanel by remember { mutableStateOf("speed") }
    var shownPanel by remember { mutableStateOf<String?>(null) } // what is on screen; lags behind `panel` so a swap can close the old menu first
    var audioDlg by remember { mutableStateOf(false) }
    val curAuto by rememberUpdatedState(autoNext)
    val curRepeat by rememberUpdatedState(repMode)
    var ended by remember { mutableStateOf(false) }
    var replayAsk by remember { mutableStateOf(false) }
    val curShuffle by rememberUpdatedState(shuffle)

    val player = remember(video.id) {
        val builder = ExoPlayer.Builder(ctx)
            .setSeekBackIncrementMs(prefs.skip * 1000L)
            .setSeekForwardIncrementMs(prefs.skip * 1000L)
            .setHandleAudioBecomingNoisy(prefs.onLost == 0)
            .setWakeMode(if (prefs.bgPlay) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NONE)
            .setAudioAttributes(androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        if (isLowRam) {
            val lc = androidx.media3.exoplayer.DefaultLoadControl.Builder()
                .setBufferDurationsMs(10_000, 20_000, 1_500, 3_000)
                .setTargetBufferBytes(8 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build()
            builder.setLoadControl(lc)
        }
        builder.build()
    }

    val curPlayer by rememberUpdatedState(player)
    // Android media controls in the notification shade / lock screen
    val curPrev by rememberUpdatedState(prev)
    val artBmp = rememberThumb(video)
    val mediaSess = remember(player) { PlayerMediaSession(ctx, player, { curPrev?.let { curSelect(it) } }, { curNext?.let { curSelect(it) } }) }
    DisposableEffect(mediaSess) { onDispose { mediaSess.release() } }
    LaunchedEffect(mediaSess, video.id, artBmp, prev, next) { mediaSess.info(video.name, artBmp?.asAndroidBitmap(), prev != null, next != null) }
    val askNotif = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            val sp = ctx.getSharedPreferences("pebble_misc", Context.MODE_PRIVATE)
            if (!sp.getBoolean("asked_notif", false)) { sp.edit().putBoolean("asked_notif", true).apply(); askNotif.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    var firstLoad by remember(video.id) { mutableStateOf(true) }
    LaunchedEffect(player, subUri) {
        val keep = if (firstLoad) 0L else player.currentPosition
        val wasPlaying = if (firstLoad) curPrefs.autoplay else player.playWhenReady
        val b = MediaItem.Builder().setUri(video.uri)
        subUri?.takeIf { !isAssName(subName) }?.let { u ->
            val mime = when {
                subName.endsWith(".vtt", true) -> MimeTypes.TEXT_VTT
                subName.endsWith(".ttml", true) || subName.endsWith(".dfxp", true) || subName.endsWith(".xml", true) -> MimeTypes.APPLICATION_TTML
                subName.endsWith(".ass", true) || subName.endsWith(".ssa", true) -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            b.setSubtitleConfigurations(listOf(MediaItem.SubtitleConfiguration.Builder(u).setMimeType(mime).setLanguage("und").setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()))
        }
        var start = keep
        if (firstLoad && curPrefs.resume) curPrefs.progress[uriStr]?.let { if (it.dur > 0 && it.pos < it.dur - 5000) start = it.pos }
        player.setMediaItem(b.build(), start)
        player.setPlaybackSpeed(curPrefs.speed)
        player.prepare()
        player.playWhenReady = wasPlaying
        firstLoad = false
    }
    LaunchedEffect(prefs.onLost) { player.setHandleAudioBecomingNoisy(prefs.onLost == 0) }
    LaunchedEffect(player, repMode, queue.size) { player.repeatMode = if (repMode == 1 || (repMode == 2 && queue.size <= 1)) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(panel) {
        if (shownPanel != null && shownPanel != panel) { shownPanel = null; if (panel != null) delay(260) }
        shownPanel = panel
        panel?.let { lastPanel = it }
    }
    DisposableEffect(player, boost) {
        var le: android.media.audiofx.LoudnessEnhancer? = null
        try {
            if (boost > 0) le = android.media.audiofx.LoudnessEnhancer(player.audioSessionId).apply { setTargetGain(boost * 300); enabled = true }
        } catch (_: Exception) { }
        onDispose { try { le?.release() } catch (_: Exception) { } }
    }
    LaunchedEffect(sleepEnd) {
        if (sleepEnd > 0) {
            val w = sleepEnd - SystemClock.elapsedRealtime()
            if (w > 0) delay(w)
            player.pause(); sleepEnd = 0L
            pebbleToast(ctx, t("Sleep timer ended"))
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var dur by remember { mutableLongStateOf(0L) }
    var pos by remember { mutableLongStateOf(0L) }
    var buffering by remember { mutableStateOf(true) }
    // true once the video has really loaded (READY); controls stay hidden before that, even if loading ends in an error
    var ready by remember(player) { mutableStateOf(player.playbackState == Player.STATE_READY) }
    var error by remember(video.id) { mutableStateOf<PlaybackException?>(null) }
    var failing by remember(video.id) { mutableStateOf<PlaybackException?>(null) } // error seen, screen still waiting
    var speed by remember { mutableFloatStateOf(prefs.speed) }
    var boosting by remember { mutableStateOf(false) } // press-and-hold fast playback
    val curSpeed by rememberUpdatedState(speed)
    var fit by remember { mutableIntStateOf(prefs.fit) }
    var orient by remember { mutableIntStateOf(prefs.orient) }
    var vSize by remember { mutableStateOf(VideoSize.UNKNOWN) }
    var tracks by remember(video.id) { mutableStateOf(Tracks.EMPTY) }
    var cueText by remember(video.id) { mutableStateOf("") }
    var cueList by remember(video.id) { mutableStateOf<List<Cue>>(emptyList()) }
    var assScript by remember(video.id) { mutableStateOf<AssScript?>(null) }
    LaunchedEffect(subUri, subName) {
        assScript = null
        val u = subUri
        if (u != null && isAssName(subName)) {
            assScript = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes() }
                    parseAss(decodeSubtitleBytes(bytes))
                }.getOrNull()
            }
            if (assScript == null) pebbleToast(ctx, t("Couldn't read this subtitle file"))
        }
    }
    // .ass tracks inside an MKV are read from the file itself, so they keep every tag (colors, karaoke, animations...)
    var embAss by remember(video.id) { mutableStateOf<List<AssScript>>(emptyList()) }
    LaunchedEffect(video.id) { embAss = withContext(Dispatchers.IO) { readMkvAss(ctx, video.uri) { isActive } } }
    val embIdx = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT && it.length > 0 && isSsa(it.getTrackFormat(0)) }.indexOfFirst { it.isSelected }
    val embScript = if (subUri == null) embAss.getOrNull(embIdx) else null
    val cueLines = remember(cueList) { cueItems(cueList) }
    val noTime = remember { mutableLongStateOf(0L) }
    // .ass/.ssa (loaded or inside the video) keep their own look; the app's subtitle settings only apply to other formats
    val assMode = (subUri != null && (subName.endsWith(".ass", true) || subName.endsWith(".ssa", true))) ||
        tracks.groups.any { g -> g.type == C.TRACK_TYPE_TEXT && g.isSelected && g.length > 0 && g.getTrackFormat(0).let { isSsa(it) } }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onIsPlayingChanged(p: Boolean) { isPlaying = p }
            override fun onMediaItemTransition(item: androidx.media3.common.MediaItem?, reason: Int) { ready = player.playbackState == Player.STATE_READY }
            override fun onPlaybackStateChanged(s: Int) {
                buffering = s == Player.STATE_BUFFERING
                if (s == Player.STATE_READY) ready = true
                if (s == Player.STATE_READY) dur = player.duration.coerceAtLeast(0)
                ended = s == Player.STATE_ENDED
                if (s == Player.STATE_ENDED && (curAuto || curRepeat == 2)) {
                    (if (curShuffle) curQueue.filter { it.id != curId }.randomOrNull() else curNext)?.let { curSelect(it) }
                }
            }
            override fun onVideoSizeChanged(v: VideoSize) { if (v.width > 0 && v.height > 0) vSize = v } // a momentary empty size would flip the screen orientation
            override fun onTracksChanged(t: Tracks) { tracks = t }
            override fun onCues(cueGroup: CueGroup) { cueList = cueGroup.cues; cueText = cueGroup.cues.mapNotNull { it.text?.toString() }.joinToString("\n").trim() }
            override fun onPlayerError(e: PlaybackException) { failing = e }
        }
        player.addListener(l)
        onDispose {
            if (player.duration > 0) scope.launch(kotlinx.coroutines.NonCancellable) {
                val p = player.currentPosition; val d = player.duration
                store.saveProgress(uriStr, if (d > 0 && p > d - 3000) 0L else p, d)
            }
            player.removeListener(l)
            player.release()
        }
    }
    val bgNow by rememberUpdatedState(prefs.bgPlay)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // screen turned off with "keep playing" on: carry on; leaving the app any other way pauses
        val off = !(ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager).isInteractive
        if (!(bgNow && off)) player.pause()
    }
    var userBright by remember { mutableFloatStateOf(-1f) } // brightness set with the swipe gesture, -1 = system
    val winFocused = LocalWindowInfo.current.isWindowFocused
    fun applyBright() {
        val w = act?.window ?: return
        val want = if (userBright >= 0f) userBright else android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (w.attributes.screenBrightness != want) w.attributes = w.attributes.also { it.screenBrightness = want }
    }
    LaunchedEffect(winFocused, userBright) { applyBright() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { applyBright() }
    DisposableEffect(act) { // the system volume panel takes focus for a moment: put the brightness back the instant the window is ours again
        val v = act?.window?.decorView
        val l = android.view.ViewTreeObserver.OnWindowFocusChangeListener { applyBright() }
        v?.viewTreeObserver?.addOnWindowFocusChangeListener(l)
        onDispose { v?.viewTreeObserver?.removeOnWindowFocusChangeListener(l) }
    }

    LaunchedEffect(orient, vSize, prefs.autoFs, isTv) {
        if (isTv) return@LaunchedEffect
        act?.requestedOrientation = when {
            orient == 1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            orient == 2 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            prefs.autoFs && vSize.width > vSize.height -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    DisposableEffect(act) {
        val w = act?.window
        val c = w?.let { WindowInsetsControllerCompat(it, it.decorView) }
        c?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        c?.hide(WindowInsetsCompat.Type.systemBars())
        // always draw into the cutout area, then keep the player out of it (black border around the notch)
        w?.let { win -> win.attributes = win.attributes.also { a -> a.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES } }
        onDispose {
            w?.let { win -> win.attributes = win.attributes.also { a -> a.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT } }
            c?.show(WindowInsetsCompat.Type.systemBars())
            act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            w?.let { win -> win.attributes = win.attributes.also { a -> a.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE } }
        }
    }

    LaunchedEffect(player, isLowRam) {
        var n = 0
        val stepMs = if (isLowRam) 500L else 250L
        while (true) {
            pos = player.currentPosition
            nowMs = SystemClock.elapsedRealtime()
            if (player.duration > 0) dur = player.duration
            val saveEvery = if (isLowRam) 12 else 20
            if (++n % saveEvery == 0 && player.isPlaying && dur > 0) store.saveProgress(uriStr, pos, dur)
            delay(stepMs)
        }
    }

    // the controls appear only after the video has loaded: buffering comes first
    var show by remember { mutableStateOf(false) }
    var firstShown by remember { mutableStateOf(false) }
    LaunchedEffect(ready, isTv) {
        if (ready && !firstShown) {
            firstShown = true
            if (!isTv) show = true
        }
    }
    var scrub by remember { mutableStateOf<Float?>(null) }
    // Frame-accurate progress (read only in layout/draw, so no recomposition per frame)
    val frac = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(player, show, isPlaying) {
        if (!show) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            if (scrub == null && dur > 0) frac.floatValue = (player.currentPosition.toFloat() / dur).coerceIn(0f, 1f)
            if (!isPlaying) { delay(250) }
        }
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(show, tick, isPlaying, panel, scrub, isTv) {
        if (show && isPlaying && scrub == null && panel == null) {
            delay(if (isTv) 5500L else 3200L)
            show = false
        }
    }
    var closedOnce by remember(video.id) { mutableStateOf(false) }
    fun closeNow() {
        if (!closedOnce) {
            closedOnce = true
            onClose()
        }
    }
    BackHandler(!isTv && panel != null) { panel = null }
    BackHandler(isTv && panel == null) { closeNow() }

    var hud by remember { mutableStateOf<Pair<String, Float>?>(null) }
    var hudTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(hudTick) { if (hudTick > 0) { delay(900); hud = null } }
    var seekFlash by remember { mutableStateOf("") }
    // swipes (brightness / volume) count only when they start on the video itself: not on the header, the bottom controls or the system edges
    val dens = LocalDensity.current
    val ldir = LocalLayoutDirection.current
    val winW = LocalWindowInfo.current.containerSize.width
    val sbTop = WindowInsets.statusBars.getTop(dens)
    val navBot = WindowInsets.navigationBars.getBottom(dens)
    val sgL = WindowInsets.systemGestures.getLeft(dens, ldir)
    val sgR = WindowInsets.systemGestures.getRight(dens, ldir)
    var headRect by remember { mutableStateOf(Rect.Zero) }
    var botRect by remember { mutableStateOf(Rect.Zero) }
    var boxPos by remember { mutableStateOf(Offset.Zero) }
    val downAt = remember { floatArrayOf(0f, 0f) }
    var dragging by remember { mutableStateOf(false) }
    var seekN by remember { mutableIntStateOf(0) }
    LaunchedEffect(seekN) { if (seekFlash.isNotEmpty()) { delay(600); seekFlash = "" } }
    // Double-tap in the middle: a play/pause icon pops in and fades out, controls stay hidden.
    var playFlash by remember { mutableStateOf(false) } // true = now playing
    var playN by remember { mutableIntStateOf(0) }
    val pfA = remember { Animatable(0f) }
    val pfS = remember { Animatable(0.6f) }
    LaunchedEffect(playN) {
        if (playN == 0) return@LaunchedEffect
        pfA.snapTo(1f); pfS.snapTo(0.6f)
        launch { pfS.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 520f)) }
        delay(420)
        launch { pfS.animateTo(1.25f, tween(260, easing = FastOutSlowInEasing)) }
        pfA.animateTo(0f, tween(260))
    }

    val pickSub = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            val n = try { ctx.contentResolver.query(u, null, null, null, null)?.use { q -> if (q.moveToFirst()) q.getString(q.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else "" } ?: "" } catch (_: Exception) { "" }
            // keep a copy inside the app so the subtitle is still there next time
            scope.launch {
                val f = withContext(Dispatchers.IO) {
                    runCatching {
                        val out = java.io.File(java.io.File(ctx.filesDir, "subs").apply { mkdirs() }, "${video.id}_$n".replace(Regex("[\\\\/:*?\"<>|]"), "_"))
                        ctx.contentResolver.openInputStream(u)!!.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                        out
                    }.getOrNull()
                }
                subName = n; subUri = if (f != null) Uri.fromFile(f) else u; subs = true
            }
        }
    }

    fun applySpeed(v: Float, save: Boolean) {
        val s = v.coerceIn(0.25f, 3f)
        speed = s; player.setPlaybackSpeed(s)
        if (save) scope.launch { store.put(K.speed, s) }
    }
    fun applyFit(v: Int) { fit = v; scope.launch { store.put(K.fit, v) } }
    fun pipParams(): android.app.PictureInPictureParams {
        val b = android.app.PictureInPictureParams.Builder().setActions(mediaSess.pipActions())
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) b.setAutoEnterEnabled(prefs.autoPip && isPlaying)
            if (vSize.width > 0 && vSize.height > 0) {
                val r = vSize.width.toFloat() / vSize.height
                if (r in 0.45f..2.3f) b.setAspectRatio(android.util.Rational(vSize.width, vSize.height))
            }
        return b.build()
    }
    fun enterPip() {
        if (!hasPip) { pebbleToast(ctx, t("Picture-in-picture isn't available")); return }
        try {
            show = false; panel = null
            act?.enterPictureInPictureMode(pipParams())
        } catch (_: Exception) { pebbleToast(ctx, t("Picture-in-picture isn't available")) }
    }
    LaunchedEffect(isPlaying, prev, next, vSize, prefs.autoPip, hasPip) { if (hasPip) runCatching { act?.setPictureInPictureParams(pipParams()) } }
    val autoPipNow by rememberUpdatedState(prefs.autoPip)
    DisposableEffect(player, hasPip) {
        // Android 10-11: enter from onUserLeaveHint; 12+ uses auto-enter set in pipParams()
        PipHook.enter = {
            if (hasPip && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S && autoPipNow && player.isPlaying && act?.isInPictureInPictureMode == false) enterPip()
        }
        onDispose {
            PipHook.enter = null
            if (hasPip && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) runCatching { act?.setPictureInPictureParams(android.app.PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()) }
        }
    }
    fun go(v: Video?) { if (v != null) onSelect(v) }
    fun pickNext(): Video? = if (shuffle) queue.filter { it.id != video.id }.randomOrNull() else next
    fun togglePanel(id: String) { panel = if (panel == id) null else id; tick++ }
    fun pickTrack(g: Tracks.Group) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0)).build()
    }

    val cs = MaterialTheme.colorScheme
    // notch: keep the top/bottom clear, and the same space on BOTH sides so everything stays centred
    val cutV = WindowInsets.displayCutout.only(WindowInsetsSides.Vertical)
    val cutPad = WindowInsets.displayCutout.asPaddingValues()
    val rightInset = cutPad.calculateRightPadding(LocalLayoutDirection.current)
    val sideInset = maxOf(cutPad.calculateLeftPadding(LocalLayoutDirection.current), cutPad.calculateRightPadding(LocalLayoutDirection.current))
    val playerFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var tvOkHoldJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var tvOkBoosted by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { tvOkHoldJob?.cancel() }
    }
    LaunchedEffect(show, panel) {
        if (tvOkBoosted && (show || panel != null)) {
            tvOkHoldJob?.cancel()
            tvOkHoldJob = null
            tvOkBoosted = false
            boosting = false
            curPlayer.setPlaybackSpeed(curSpeed)
        }
    }
    LaunchedEffect(ready, show, panel, isTv) {
        if (!show && panel == null && ready) {
            if (isTv) delay(40)
            runCatching { playerFocus.requestFocus() }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerFocus)
            .focusable()
            .onPreviewKeyEvent { ev ->
                val native = ev.nativeKeyEvent
                val code = native.keyCode
                if (code == android.view.KeyEvent.KEYCODE_BACK && isTv && panel == null) {
                    if (native.action == android.view.KeyEvent.ACTION_UP && !native.isCanceled) {
                        closeNow()
                    }
                    return@onPreviewKeyEvent true
                }
                if (isTv && !show && panel == null && (code == android.view.KeyEvent.KEYCODE_DPAD_CENTER || code == android.view.KeyEvent.KEYCODE_ENTER || code == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                    when (native.action) {
                        android.view.KeyEvent.ACTION_DOWN -> {
                            if (native.repeatCount == 0) {
                                tvOkBoosted = false
                                tvOkHoldJob?.cancel()
                                tvOkHoldJob = scope.launch {
                                    delay(420L)
                                    tvOkBoosted = true
                                    boosting = true
                                    curPlayer.setPlaybackSpeed(curPrefs.holdSpeed)
                                    hud = null
                                }
                            }
                            return@onPreviewKeyEvent true
                        }
                        android.view.KeyEvent.ACTION_UP -> {
                            tvOkHoldJob?.cancel()
                            tvOkHoldJob = null
                            if (tvOkBoosted) {
                                tvOkBoosted = false
                                boosting = false
                                curPlayer.setPlaybackSpeed(curSpeed)
                            } else if (!native.isCanceled) {
                                seekFlash = ""
                                show = true
                                tick++
                            }
                            return@onPreviewKeyEvent true
                        }
                    }
                }
                if (native.action != android.view.KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                val step = curPrefs.skip * 1000L
                val total = if (player.duration > 0) player.duration else Long.MAX_VALUE
                fun seekDelta(deltaMs: Long, flashPrefix: String) {
                    val target = (player.currentPosition + deltaMs).coerceIn(0L, total)
                    player.seekTo(target)
                    pos = target
                    if (dur > 0) frac.floatValue = (target.toFloat() / dur).coerceIn(0f, 1f)
                    seekFlash = "$flashPrefix${curPrefs.skip}s"
                    seekN++
                }
                when (code) {
                    android.view.KeyEvent.KEYCODE_ESCAPE -> if (isTv && panel == null && native.repeatCount == 0) {
                        closeNow()
                        true
                    } else false
                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        if (player.isPlaying) player.pause() else player.play()
                        playFlash = player.playWhenReady; playN++; tick++
                        true
                    }
                    android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> { player.play(); playFlash = true; playN++; tick++; true }
                    android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> { player.pause(); playFlash = false; playN++; tick++; true }
                    android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> { pickNext()?.let { go(it) }; true }
                    android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> { prev?.let { go(it) }; true }
                    android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        seekDelta(-step, "r−"); tick++
                        true
                    }
                    android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        seekDelta(step, "f+"); tick++
                        true
                    }
                    android.view.KeyEvent.KEYCODE_DPAD_LEFT -> if (!show && panel == null) {
                        seekDelta(-step, "r−")
                        if (!isTv) tick++
                        true
                    } else { tick++; false }
                    android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> if (!show && panel == null) {
                        seekDelta(step, "f+")
                        if (!isTv) tick++
                        true
                    } else { tick++; false }
                    android.view.KeyEvent.KEYCODE_DPAD_UP,
                    android.view.KeyEvent.KEYCODE_DPAD_DOWN -> if (!show && panel == null) {
                        show = true; tick++; true
                    } else { tick++; false }
                    android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                    android.view.KeyEvent.KEYCODE_ENTER -> if (!show && panel == null) {
                        if (isTv) {
                            seekFlash = ""
                            show = true; tick++
                        } else {
                            val will = !player.playWhenReady
                            if (will) player.play() else player.pause()
                            playFlash = will; playN++; show = true; tick++
                        }
                        true
                    } else { tick++; false }
                    else -> false
                }
            },
    ) {
        val land = maxWidth > maxHeight
        val endPad by animateDpAsState(if (land && !isTv && panel != null) 300.dp else 0.dp, label = "endPad")
        val effFit = if (ratio > 0f && fit == 0) 1 else fit

        Box(Modifier.fillMaxSize().windowInsetsPadding(cutV).padding(start = sideInset, end = sideInset + endPad.coerceAtLeast(0.dp)), contentAlignment = Alignment.Center) {
            AndroidView(
                factory = {
                    PlayerView(it).apply {
                        useController = false
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                        isFocusable = false
                        isFocusableInTouchMode = false
                        descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    }
                },
                update = {
                    it.player = player
                    it.resizeMode = when (effFit) {
                        1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        3 -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                    it.keepScreenOn = prefs.wake
                    it.subtitleView?.visibility = android.view.View.GONE
                },
                modifier = if (ratio > 0f) Modifier.aspectRatio(ratio) else Modifier.fillMaxSize(),
            )
        }

        Box(
            // gestures cover the video area only: with a side panel open, the thirds (rewind / pause / forward) are measured on the video
            Modifier.fillMaxSize().padding(start = sideInset, end = sideInset + endPad.coerceAtLeast(0.dp))
                .onGloballyPositioned { boxPos = it.positionInRoot() }
                .pointerInput(Unit) { awaitEachGesture { val d = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); downAt[0] = d.position.x; downAt[1] = d.position.y } }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { show = !show; tick++ },
                        onPress = { tryAwaitRelease(); if (boosting) { boosting = false; curPlayer.setPlaybackSpeed(curSpeed) } },
                        onLongPress = { boosting = true; curPlayer.setPlaybackSpeed(curPrefs.holdSpeed); hud = null },
                        onDoubleTap = { o ->
                            val pl = curPlayer
                            val step = curPrefs.skip * 1000L
                            val w = size.width
                            val total = if (pl.duration > 0) pl.duration else Long.MAX_VALUE
                            when {
                                o.x < w / 3f -> { pl.seekTo((pl.currentPosition - step).coerceAtLeast(0L)); seekFlash = "r−${curPrefs.skip}s"; seekN++ }
                                o.x > w * 2f / 3f -> { pl.seekTo((pl.currentPosition + step).coerceAtMost(total)); seekFlash = "f+${curPrefs.skip}s"; seekN++ }
                                else -> { val will = !pl.playWhenReady; if (will) pl.play() else pl.pause(); playFlash = will; playN++ }
                            }
                        },
                    )
                }
                .pointerInput(sbTop, navBot, sgL, sgR, winW) {
                    var left = true
                    var acc = 0f
                    var allowed = true
                    detectVerticalDragGestures(
                        onDragStart = { o ->
                            left = o.x < size.width / 2f; acc = 0f
                            val p = Offset(downAt[0] + boxPos.x, downAt[1] + boxPos.y)
                            allowed = p.y > sbTop && p.y < boxPos.y + size.height - navBot && p.x > sgL && p.x < winW - sgR &&
                                !(show && ready && (headRect.contains(p) || botRect.contains(p)))
                            dragging = allowed
                        },
                        onDragEnd = { dragging = false; hudTick++ }, onDragCancel = { dragging = false; hudTick++ },
                    ) { change, dy ->
                        if (!allowed) return@detectVerticalDragGestures
                        change.consume()
                        val d = -dy / size.height * 1.4f
                        if (left) {
                            val win = act?.window ?: return@detectVerticalDragGestures
                            val cur = win.attributes.screenBrightness.let { if (it < 0f) readBrightness(ctx) / 255f else it }
                            val nv = (cur + d).coerceIn(0.02f, 1f)
                            win.attributes = win.attributes.also { it.screenBrightness = nv }
                            userBright = nv
                            hud = "brightness_6" to nv
                        } else {
                            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            acc += d * max
                            val steps = acc.toInt()
                            if (steps != 0) {
                                acc -= steps
                                val nv = (am.getStreamVolume(AudioManager.STREAM_MUSIC) + steps).coerceIn(0, max)
                                am.setStreamVolume(AudioManager.STREAM_MUSIC, nv, 0)
                            }
                            hud = "volume_up" to am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
                        }
                        hudTick++
                    }
                },
        )

        if ((buffering || failing != null || !ready) && error == null) Box(
            Modifier.fillMaxSize().windowInsetsPadding(cutV).padding(start = sideInset, end = sideInset + endPad.coerceAtLeast(0.dp)),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.LoadingIndicator(Modifier.size(56.dp))
        }
        if (pfA.value > 0f || seekFlash.isNotEmpty()) Box(
            Modifier.fillMaxSize().padding(start = sideInset, end = sideInset + endPad.coerceAtLeast(0.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (pfA.value > 0f) Box(
                Modifier.size(88.dp).graphicsLayer { alpha = pfA.value; scaleX = pfS.value; scaleY = pfS.value }
                    .clip(CircleShape).background(Color(0x99000000)),
                contentAlignment = Alignment.Center,
            ) { Icon(if (playFlash) "play_arrow" else "pause", null, Modifier.size(48.dp), tint = Color.White, fill = true) }
            if (seekFlash.isNotEmpty()) Row(
                Modifier.clip(RoundedCornerShape(28.dp)).background(Color(0x99000000)).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(if (seekFlash[0] == 'r') "skip_b:${curPrefs.skip}" else "skip_f:${curPrefs.skip}", null, Modifier.size(30.dp), tint = Color.White, fill = true)
                Text(seekFlash.drop(1), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        hud?.let { (ic, v) ->
            if (isTv) {
                TvPlayerHud(ic, v, Modifier.align(Alignment.TopCenter).padding(top = 48.dp))
            } else Row(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xB80A0814)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(if (ic == "volume_up" && v <= 0f) "volume_off" else ic, null, Modifier.size(24.dp), tint = cs.primary)
                LinearProgressIndicator(progress = { v }, modifier = Modifier.size(width = 110.dp, height = 6.dp), drawStopIndicator = {})
                Text("${(v * 100).roundToInt()}%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        if (boosting) {
            if (isTv) {
                TvBoostPill("${fmtSpeed(curPrefs.holdSpeed)} speed", Modifier.align(Alignment.TopCenter).padding(top = 48.dp))
            } else Row(
                Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xB80A0814)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon("speed", null, Modifier.size(22.dp), tint = cs.primary)
                Text("${fmtSpeed(curPrefs.holdSpeed)} speed", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }
        }
        val subArea = Modifier.padding(start = sideInset, end = sideInset + endPad.coerceAtLeast(0.dp))
        var tvBotControlsH by remember { mutableStateOf(220.dp) }
        var upDismissed by remember(video.id) { mutableStateOf(false) }
        var replayDismissed by remember(video.id) { mutableStateOf(false) }
        LaunchedEffect(ended) { if (!ended) { upDismissed = false; replayDismissed = false } }
        val upTarget = remember(video.id, ended, autoNext, repMode) { if (ended && !autoNext && repMode == 0) pickNext() else null }
        val showUp = upTarget != null && !upDismissed && !inPip
        val autoReplay = ended && !autoNext && repMode == 0 && upTarget == null && !inPip && !replayDismissed
        val busy = boosting || dragging || hud != null || (!isTv && seekFlash.isNotEmpty()) || (!isTv && pfA.value > 0f) || showUp
        val controlsShown = show && ready && !busy
        val tvAssLift by animateDpAsState(if (isTv && controlsShown) tvBotControlsH + 10.dp else 0.dp, label = "tvAssLift")

        val ass = assScript ?: embScript
        if (subs && ass != null) AssFile(ass, player, vSize, subArea, bottomLift = tvAssLift.coerceAtLeast(0.dp))
        else if (subs && assMode && cueLines.isNotEmpty()) SubLayer(cueLines, vSize, noTime, subArea, bottomLift = tvAssLift.coerceAtLeast(0.dp))
        if (subs && !assMode && cueList.isNotEmpty()) {
            val richCues = remember(cueList) { cueList.mapNotNull { it.text }.map { parseRichCue(it, keepColors = true) }.filter { it.plainText.isNotBlank() } }
            if (richCues.isNotEmpty()) {
                val topAlign = richCues.any { (it.align ?: 2) >= 7 }
                val midAlign = !topAlign && richCues.any { (it.align ?: 2) in 4..6 }
                val subBottomTarget = if (isTv) {
                    if (controlsShown) tvBotControlsH + 10.dp else 30.dp
                } else {
                    if (show) 112.dp else 30.dp
                }
                val subBottom by animateDpAsState(subBottomTarget, label = "subBottom")
                val sp = if (inPip) listOf(8, 9, 10, 12)[subSize].sp else listOf(14, 16, 19, 24)[subSize].sp
                val boxAlign = when {
                    topAlign -> Alignment.TopCenter
                    midAlign -> Alignment.Center
                    else -> Alignment.BottomCenter
                }
                val padMod = when {
                    inPip -> Modifier.padding(horizontal = 4.dp, vertical = 4.dp).heightIn(max = maxHeight * 0.4f)
                    topAlign -> Modifier.windowInsetsPadding(cutV).statusBarsPadding().padding(start = 28.dp + sideInset, end = 28.dp + sideInset + endPad.coerceAtLeast(0.dp), top = 56.dp).heightIn(max = maxHeight * 0.4f)
                    else -> Modifier.windowInsetsPadding(cutV).navigationBarsPadding().padding(start = 28.dp + sideInset, end = 28.dp + sideInset + endPad.coerceAtLeast(0.dp), bottom = if (midAlign) 0.dp else subBottom.coerceAtLeast(0.dp)).heightIn(max = maxHeight * 0.5f)
                }
                Box(
                    Modifier.align(boxAlign).fillMaxWidth().then(padMod),
                    contentAlignment = boxAlign,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        richCues.forEach { rc ->
                            val ta = when ((rc.align ?: 2) % 3) {
                                1 -> TextAlign.Start
                                0 -> TextAlign.End
                                else -> TextAlign.Center
                            }
                            Text(
                                rc.annotated, color = Color.White, textAlign = ta,
                                style = TextStyle(fontSize = sp, lineHeight = sp * 1.35f, fontWeight = FontWeight.SemiBold, shadow = if (subBg == 0) Shadow(Color.Black, Offset(0f, 2f), 6f) else null),
                                modifier = Modifier.clip(RoundedCornerShape(if (inPip) 6.dp else 14.dp)).background(when (subBg) { 0 -> Color.Transparent; 1 -> Color(0xBD0A0814); else -> Color(0xF0000000) }).padding(horizontal = if (inPip) 5.dp else 14.dp, vertical = if (inPip) 2.dp else 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (replayAsk || autoReplay) {
            val first = queue.firstOrNull() ?: video
            ReplayDialog(
                cur = video,
                first = first,
                queueSize = queue.size.coerceAtLeast(1),
                onThis = { replayAsk = false; replayDismissed = true; player.seekTo(0); player.play(); tick++ },
                onFirst = { replayAsk = false; replayDismissed = true; if (first.id == video.id) { player.seekTo(0); player.play() } else onSelect(first); tick++ },
                onDismiss = { replayAsk = false; replayDismissed = true },
            )
        }
        PAnim(showUp, Modifier.fillMaxSize(), enter = fadeIn() + scaleIn(initialScale = 0.92f), exit = fadeOut() + scaleOut(targetScale = 0.92f)) {
            upTarget?.let {
                if (isTv) TvUpNext(it, prefs.upSecs, onPlay = { go(it) }, onCancel = { upDismissed = true })
                else UpNext(it, prefs.upSecs, onPlay = { go(it) }, onCancel = { upDismissed = true })
            }
        }
        PAnim(controlsShown, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
            val padEnd = endPad.coerceAtLeast(0.dp)
            if (isTv) {
                val replay = ended && repMode == 0 && (!autoNext || (if (shuffle) queue.size > 1 else next == null))
                TvPlayerControls(
                    video = video,
                    isPlaying = isPlaying,
                    ended = ended,
                    repMode = repMode,
                    autoNext = autoNext,
                    shuffle = shuffle,
                    queueSize = queue.size,
                    hasPrev = prev != null,
                    hasNext = pickNext() != null,
                    skipSecs = curPrefs.skip,
                    panel = panel,
                    speed = speed,
                    subsOn = subUri != null && subs,
                    sleepActive = sleepEnd > 0,
                    pos = pos,
                    dur = dur,
                    fraction = frac.floatValue,
                    padEnd = padEnd,
                    onClose = onClose,
                    onHide = { show = false },
                    onTogglePanel = ::togglePanel,
                    onPrev = { go(prev) },
                    onSkipBack = {
                        val target = (player.currentPosition - curPrefs.skip * 1000L).coerceAtLeast(0L)
                        player.seekTo(target)
                        pos = target
                        if (dur > 0) frac.floatValue = (target.toFloat() / dur).coerceIn(0f, 1f)
                        seekFlash = "r−${curPrefs.skip}s"; seekN++; tick++
                    },
                    onPlayPauseOrReplay = {
                        if (replay) {
                            if (queue.size > 1) replayAsk = true else { player.seekTo(0); player.play() }
                        } else if (player.isPlaying) player.pause() else player.play()
                        tick++
                    },
                    onSkipForward = {
                        val target = (player.currentPosition + curPrefs.skip * 1000L).coerceAtMost(player.duration.coerceAtLeast(0L))
                        player.seekTo(target)
                        pos = target
                        if (dur > 0) frac.floatValue = (target.toFloat() / dur).coerceIn(0f, 1f)
                        seekFlash = "f+${curPrefs.skip}s"; seekN++; tick++
                    },
                    onNext = { go(pickNext()) },
                    onSeekBy = { deltaMs ->
                        val total = player.duration.coerceAtLeast(0L)
                        val target = (player.currentPosition + deltaMs).coerceIn(0L, total)
                        player.seekTo(target)
                        pos = target
                        if (dur > 0) frac.floatValue = (target.toFloat() / dur).coerceIn(0f, 1f)
                        seekFlash = if (deltaMs < 0) "r−${curPrefs.skip}s" else "f+${curPrefs.skip}s"
                        seekN++; tick++
                    },
                    onCycleRepeat = { repMode = (repMode + 1) % 3 },
                    onKeepAlive = { tick++ },
                    onBottomHeight = { if (it > 0.dp) tvBotControlsH = it },
                )
            } else {
            val corner by animateDpAsState(if (isPlaying) 20.dp else 30.dp, label = "playCorner")
            val glass = pGlass
            val rim = pRim
            Box(Modifier.fillMaxSize()) {
                // header: its background runs edge to edge (through the camera notch); only the content stays clear of it
                Row(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().onGloballyPositioned { headRect = it.boundsInRoot() }.background(Brush.verticalGradient(listOf(pScrim, Color.Transparent)))
                        .windowInsetsPadding(cutV).statusBarsPadding().padding(start = 10.dp + sideInset, end = 10.dp + sideInset + padEnd, top = 6.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(glass).border(1.dp, rim, CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                        Icon("arrow_back", t("Back"), Modifier.size(20.dp), tint = pFg)
                    }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(glass).border(1.dp, rim, RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 5.dp)) {
                        Text(video.name, color = pFg, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    Row(Modifier.clip(RoundedCornerShape(22.dp)).background(glass).border(1.dp, rim, RoundedCornerShape(22.dp)).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        PBtn("screen_rotation", t("Rotate"), 36.dp, bg = if (orient != 0) cs.primary else Color.Transparent, tint = if (orient != 0) cs.onPrimary else pFg,
                            onClick = { orient = (orient + 1) % 3; pebbleToast(ctx, ORIENTS[orient]) })
                        PBtn("queue_music", t("Queue"), 36.dp, bg = if (panel == "queue") cs.primary else Color.Transparent, tint = if (panel == "queue") cs.onPrimary else pFg, onClick = { togglePanel("queue") })
                    }
                }

                // transport
                Row(Modifier.align(Alignment.Center).padding(end = padEnd), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PBtn("skip_previous", t("Previous"), 36.dp, enabled = prev != null, bg = glass, onClick = { go(prev) })
                    PBtn("skip_b:${curPrefs.skip}", t("Back"), 44.dp, bg = glass, onClick = { player.seekTo((player.currentPosition - curPrefs.skip * 1000L).coerceAtLeast(0)); tick++ })
                    // repeat off and nothing left to play: the play button becomes replay
                    val replay = ended && repMode == 0 && (!autoNext || (if (shuffle) queue.size > 1 else next == null))
                    Box(
                        Modifier.size(58.dp).clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))).background(cs.primary)
                            .clickable { if (replay) { if (queue.size > 1) replayAsk = true else { player.seekTo(0); player.play() } } else if (player.isPlaying) player.pause() else player.play(); tick++ },
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (replay) "restart_alt" else if (isPlaying) "pause" else "play_arrow", if (replay) t("Replay") else t("Play or pause"), Modifier.size(32.dp), tint = cs.onPrimary) }
                    PBtn("skip_f:${curPrefs.skip}", t("Forward"), 44.dp, bg = glass, onClick = { player.seekTo((player.currentPosition + curPrefs.skip * 1000L).coerceAtMost(player.duration.coerceAtLeast(0))); tick++ })
                    PBtn("skip_next", t("Next"), 36.dp, enabled = pickNext() != null, bg = glass, onClick = { go(pickNext()) })
                }

                // bottom card: seek bar, then the tools in two groups
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().onGloballyPositioned { botRect = it.boundsInRoot() }.windowInsetsPadding(cutV).navigationBarsPadding()
                        .padding(start = 10.dp + sideInset, end = 10.dp + sideInset + padEnd, bottom = 6.dp)
                        .clip(RoundedCornerShape(26.dp)).background(glass).border(1.dp, rim, RoundedCornerShape(26.dp)).padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fmt(scrub?.let { (it * dur).toLong() } ?: pos), color = pFg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Scrubber(
                            playing = isPlaying,
                            value = { scrub ?: frac.floatValue },
                            onChange = { scrub = it },
                            onFinish = { f -> player.seekTo((f * dur).toLong()); scrub = null },
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        )
                        Text(fmt(dur), color = pFg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.clip(RoundedCornerShape(20.dp)).background(pSoft).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            IBtn("graphic_eq", t("Audio"), panel == "audio") { togglePanel("audio") }
                            IBtn("speed", t("Playback speed"), panel == "speed" || speed != 1f, if (speed != 1f) fmtSpeed(speed) else null) { togglePanel("speed") }
                            IBtn("closed_caption", t("Subtitles"), panel == "subs" || (subUri != null && subs)) { togglePanel("subs") }
                        }
                        Row(Modifier.clip(RoundedCornerShape(20.dp)).background(pSoft).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            IBtn(if (repMode == 1) "repeat_one" else "repeat", when (repMode) { 1 -> t("Repeat one"); 2 -> t("Repeat all"); else -> t("Repeat") }, repMode != 0) { repMode = (repMode + 1) % 3 }
                            IBtn("timer", t("Sleep timer"), panel == "sleep" || sleepEnd > 0) { togglePanel("sleep") }
                            IBtn("picture_in_picture_alt", t("Pop-out"), false) { enterPip() }
                            IBtn("aspect_ratio", t("Video ratio"), panel == "ratio") { togglePanel("ratio") }
                        }
                    }
                }
            }
            }
        }

        if (isTv && panel != null) {
            val shown = panel ?: lastPanel
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { panel = null },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            ) {
                TvPlayerPanel(
                    shown = shown,
                    video = video,
                    queue = queue,
                    prefs = prefs,
                    am = am,
                    tracks = tracks,
                    speed = speed,
                    subs = subs,
                    subUri = subUri,
                    subName = subName,
                    assMode = assMode,
                    subSize = subSize,
                    subBg = subBg,
                    muted = muted,
                    boost = boost,
                    fit = fit,
                    ratio = ratio,
                    sleepEnd = sleepEnd,
                    nowMs = nowMs,
                    pos = pos,
                    dur = dur,
                    shuffle = shuffle,
                    autoNext = autoNext,
                    onClose = { panel = null },
                    onApplySpeed = { v, save -> applySpeed(v, save) },
                    onSubsChange = { subs = it },
                    onPickSubFile = { pickSub.launch(arrayOf("*/*")) },
                    onPickTrack = { pickTrack(it) },
                    onSubSize = { subSize = it },
                    onSubBg = { subBg = it },
                    onRemoveSub = { subUri = null; subName = "" },
                    onMutedChange = { muted = it },
                    onBoostChange = { boost = it },
                    onOpenAudioOutput = { audioDlg = true },
                    onApplyFit = { applyFit(it) },
                    onRatioChange = { ratio = it },
                    onSleepEnd = { sleepEnd = it },
                    onShuffleToggle = { shuffle = !shuffle },
                    onAutoNextToggle = { autoNext = !autoNext },
                    onSelectVideo = { panel = null; onSelect(it) },
                )
            }
        }

        PAnim(
            shownPanel != null && !isTv,
            Modifier.align(if (land) Alignment.CenterEnd else Alignment.BottomCenter),
            enter = if (land) slideInHorizontally { it } + fadeIn() else slideInVertically { it } + fadeIn(),
            exit = if (land) slideOutHorizontally { it } + fadeOut() else slideOutVertically { it } + fadeOut(),
        ) {
            val shown = shownPanel ?: lastPanel
            val (pIcon, pTitle, pSub) = when (shown) {
                "speed" -> Triple("speed", t("Playback speed"), if (speed == 1f) t("Normal") else fmtSpeed(speed))
                "subs" -> Triple("closed_caption", t("Subtitles"), if (subUri != null) subName else t("No file loaded"))
                "audio" -> Triple("graphic_eq", t("Audio"), t("Volume and sound"))
                "ratio" -> Triple("aspect_ratio", t("Video ratio"), FITS[fit])
                "queue" -> Triple("queue_music", t("Up next"), t("{0} videos", queue.size))
                else -> Triple("timer", t("Sleep timer"), if (sleepEnd > 0) t("Pausing in {0} min", ((sleepEnd - nowMs) / 60000 + 1).coerceAtLeast(1)) else t("Off"))
            }
            Column(
                (if (land) Modifier.fillMaxHeight().width(300.dp)
                else Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp).heightIn(max = maxHeight * 0.6f))
                    // landscape: the menu is attached to the right edge of the screen, full height
                    .clip(if (land) RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp) else RoundedCornerShape(28.dp)).background(pPanel)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .then(if (land) Modifier.windowInsetsPadding(cutV).statusBarsPadding().navigationBarsPadding().padding(end = rightInset) else Modifier)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(14.dp)).background(cs.primary), contentAlignment = Alignment.Center) { Icon(pIcon, null, Modifier.size(22.dp), tint = cs.onPrimary) }
                    Column(Modifier.weight(1f)) {
                        Text(pTitle, color = pFg, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(pSub, color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    PBtn("close", t("Close"), 36.dp, onClick = { panel = null })
                }
                if (shown == "queue") {
                    QueuePanel(queue, video, prefs, shuffle, autoNext, Modifier.weight(1f, fill = false),
                        { shuffle = !shuffle }, { autoNext = !autoNext }) { panel = null; onSelect(it) }
                } else Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (shown) {
                        "speed" -> {
                            Text(fmtSpeed(speed), color = pFg, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PBtn("remove", t("Slower"), 44.dp, bg = pSoft, onClick = { applySpeed(speed - 0.05f, true) })
                                PebbleSlider(speed, { applySpeed((it * 20).roundToInt() / 20f, false) }, Modifier.weight(1f), valueRange = 0.25f..3f, onValueChangeFinished = { applySpeed(speed, true) })
                                PBtn("add", t("Faster"), 44.dp, bg = pSoft, onClick = { applySpeed(speed + 0.05f, true) })
                            }
                            Sl("tune", t("Presets"))
                            Chips(PRESETS.map { fmtSpeed(it) }, PRESETS.indexOfFirst { kotlin.math.abs(it - speed) < 0.01f }) { applySpeed(PRESETS[it], true) }
                            Wide("restart_alt", t("Normal speed")) { applySpeed(1f, true) }
                        }
                        "subs" -> {
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pSoft).clickable { subs = !subs }.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon("closed_caption", null, Modifier.size(24.dp), tint = pFg)
                                Text(t("Show subtitles"), Modifier.weight(1f), color = pFg, fontWeight = FontWeight.Bold)
                                PebbleSwitch(subs, { subs = it })
                            }
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pSoft).clickable { pickSub.launch(arrayOf("*/*")) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon("upload_file", null, Modifier.size(24.dp), tint = cs.primary)
                                Column(Modifier.weight(1f)) {
                                    Text(t("Load subtitle file"), color = pFg, fontWeight = FontWeight.Bold)
                                    Text(t("SRT or VTT from your device"), color = pFg2, fontSize = 12.sp)
                                }
                                Icon("chevron_right", null, Modifier.size(22.dp), tint = pFg3)
                            }
                            val textTr = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                            if (textTr.isNotEmpty()) {
                                Sl("subtitles", t("Subtitle tracks"))
                                textTr.forEachIndexed { i, g -> Opt("closed_caption", trackLabel(g.getTrackFormat(0), i, t("Subtitle")), g.isSelected) { pickTrack(g) } }
                            }
                            if (assMode) Sl("info", t("Styled by the .ass file: its own colors, size and position"))
                            else {
                                Sl("format_size", t("Text size"))
                                Chips(listOf(t("Small"), t("Medium"), t("Large"), "XL"), subSize) { subSize = it }
                                Sl("palette", t("Background"))
                                Chips(listOf(t("None"), t("Soft"), t("Solid")), subBg, 3) { subBg = it }
                            }
                            if (subUri != null) Wide("delete", t("Remove subtitles")) { subUri = null; subName = "" }
                        }
                        "audio" -> {
                            var vol by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)) }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                PBtn(if (muted || vol <= 0f) "volume_off" else "volume_up", t("Mute"), 52.dp, bg = if (muted) cs.primary else pSoft, tint = if (muted) cs.onPrimary else pFg, onClick = { muted = !muted })
                                Column {
                                    Text("${(vol * 100).roundToInt()}%", color = pFg, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (muted) t("Muted") else t("Volume"), color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            PebbleSlider(vol, { vol = it; am.setStreamVolume(AudioManager.STREAM_MUSIC, (it * am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt(), 0) }, Modifier.fillMaxWidth())
                            Sl("equalizer", t("Volume boost"))
                            Chips(listOf(t("Off"), "+3 dB", "+6 dB", "+9 dB"), boost) { boost = it }
                            val aTr = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                            if (aTr.size > 1) {
                                Sl("graphic_eq", t("Audio tracks"))
                                aTr.forEachIndexed { i, g -> Opt("music_note", trackLabel(g.getTrackFormat(0), i, t("Track")), g.isSelected) { pickTrack(g) } }
                            }
                            Wide("headphones", t("Audio output")) { audioDlg = true }
                        }
                        "ratio" -> {
                            Sl("aspect_ratio", t("Scaling"))
                            Chips(FITS, fit) { applyFit(it) }
                            Sl("crop", t("Aspect ratio"))
                            Chips(RATIOS.map { it.second }, RATIOS.indexOfFirst { kotlin.math.abs(it.first - ratio) < 0.01f }, 3) { ratio = RATIOS[it].first }
                            Text(t("A chosen aspect ratio crops the picture to that frame. Pick Auto to use the video's own shape."), color = pFg2, fontSize = 12.sp)
                        }
                        else -> {
                            Sl("timer", t("Pause playback after"))
                            val mins = listOf(0, 15, 30, 45, 60, 90)
                            Chips(mins.map { if (it == 0) t("Off") else t("{0} min", it) }, if (sleepEnd == 0L) 0 else -1, 3) {
                                sleepEnd = if (mins[it] == 0) 0L else SystemClock.elapsedRealtime() + mins[it] * 60000L
                            }
                        }
                    }
                }
            }
        }

        // Error found: keep "buffering" and freeze the controls for a moment, then show the error.
        failing?.let { f ->
            LaunchedEffect(f) { delay(1800); error = f }
            if (error == null) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } })
        }
        error?.let { e -> PlayerErrorScreen(e, video, { error = null; failing = null; player.prepare(); player.play() }, onClose) }
    }

    if (audioDlg) {
        AudioOutputDialog(am, player, prefs.onLost) { audioDlg = false }
    }
}

@Composable
internal fun PBtn(icon: String, desc: String, size: Dp, modifier: Modifier = Modifier, enabled: Boolean = true, bg: Color = Color.Transparent, tint: Color = pFg, onClick: () -> Unit) {
    Box(
        modifier.size(size).tvFocusRing(CircleShape, focusedWidth = 2.5.dp).clip(CircleShape).background(bg).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, Modifier.size(size * 0.52f), tint = tint.copy(alpha = if (enabled) 1f else 0.35f)) }
}

@Composable
internal fun IBtn(icon: String, desc: String, on: Boolean, badge: String? = null, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(Modifier.size(38.dp).tvFocusRing(CircleShape, focusedWidth = 2.5.dp).clip(CircleShape).background(if (on) cs.primary else Color.Transparent).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, Modifier.size(21.dp), tint = if (on) cs.onPrimary else pFg)
        if (badge != null) Text(badge, Modifier.align(Alignment.BottomEnd).padding(end = 1.dp, bottom = 2.dp), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = if (on) cs.onPrimary else pFg)
    }
}

@Composable
internal fun Sl(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        Icon(icon, null, Modifier.size(18.dp), tint = pFg2)
        Text(text.uppercase(), color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
    }
}

@Composable
internal fun Chips(opts: List<String>, sel: Int, cols: Int = 4, onSel: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.withIndex().chunked(cols).forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.forEach { (i, o) ->
                    Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(14.dp)).background(if (i == sel) cs.primary else pSoft).clickable { onSel(i) }, contentAlignment = Alignment.Center) {
                        Text(o, color = if (i == sel) cs.onPrimary else pFg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                    }
                }
                repeat(cols - r.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun Wide(icon: String, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(16.dp)).background(pSoft).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = pFg)
        Text(text, color = pFg, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
internal fun Opt(icon: String, text: String, sel: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (sel) cs.primary.copy(alpha = 0.28f) else pSoft).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = pFg)
        Text(text, Modifier.weight(1f), color = pFg, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sel) Icon("check", null, Modifier.size(22.dp), tint = cs.primary)
    }
}

@Composable
internal fun Toggle(icon: String, text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.height(40.dp).clip(RoundedCornerShape(14.dp)).background(if (on) cs.primary else pSoft).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = if (on) cs.onPrimary else pFg)
        Text(text, color = if (on) cs.onPrimary else pFg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun AudioOutputDialog(am: AudioManager, player: ExoPlayer, onLost: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var devices by remember { mutableStateOf(listOutputs(am)) }
    var chosen by remember { mutableIntStateOf(-1) } // device id, -1 = automatic
    val lostPolicy by rememberUpdatedState(onLost)
    // Re-routing needs a fresh audio track on some phones, so a seek in place makes the new output take effect right away.
    fun route(d: AudioDeviceInfo?) {
        // Pinning a Bluetooth device makes the audio stutter, so Bluetooth is left to Android's own routing; the phone, wired and USB are pinned.
        player.setPreferredAudioDevice(if (d != null && !isBt(d)) d else null)
        player.seekTo(player.currentPosition) // a fresh audio track makes the new output take effect right away
    }

    DisposableEffect(am) {
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) { devices = listOutputs(am) }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
                devices = listOutputs(am)
                removed.firstOrNull { isBt(it) || it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }?.let {
                    if (it.id == chosen) { chosen = -1; route(null) }
                    pebbleToast(ctx, "${deviceLabel(it)} disconnected" + if (lostPolicy == 1) " · still playing" else " · paused")
                }
            }
        }
        am.registerAudioDeviceCallback(cb, null)
        onDispose { am.unregisterAudioDeviceCallback(cb) }
    }

    Dialog(onClose, androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        val cs = MaterialTheme.colorScheme
        val active = devices.firstOrNull { it.id == chosen } ?: devices.firstOrNull { isBt(it) }
            ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET } ?: devices.firstOrNull()
        Column(
            Modifier.padding(16.dp).widthIn(max = 420.dp).fillMaxWidth().heightIn(max = 560.dp)
                .clip(RoundedCornerShape(30.dp)).background(pDialog).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(cs.primary), contentAlignment = Alignment.Center) { Icon("headphones", null, Modifier.size(24.dp), tint = cs.onPrimary) }
                Column(Modifier.weight(1f)) {
                    Text(t("Audio output"), color = pFg, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Text(if (chosen == -1) t("Automatic") else t("Fixed to one device"), color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                PBtn("close", t("Close"), 36.dp, bg = pSoft, onClick = onClose)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(cs.primary.copy(alpha = 0.38f), cs.tertiary.copy(alpha = 0.26f)))).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(pSoft2), contentAlignment = Alignment.Center) { Icon(audioIcon(active), null, Modifier.size(26.dp), tint = pFg) }
                Column(Modifier.weight(1f)) {
                    Text("PLAYING ON", color = pFg2, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text(active?.let { deviceLabel(it) } ?: t("Phone speaker"), color = pFg, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Sl("devices", t("Choose where sound plays"))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                @Composable
                fun item(icon: String, label: String, sub: String, sel: Boolean, onClick: () -> Unit) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (sel) cs.primary.copy(alpha = 0.28f) else pSoft).clickable(onClick = onClick).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(if (sel) cs.primary else pSoft2), contentAlignment = Alignment.Center) {
                            Icon(icon, null, Modifier.size(22.dp), tint = if (sel) cs.onPrimary else pFg)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(label, color = pFg, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sub, color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (sel) Icon("check", null, Modifier.size(22.dp), tint = cs.primary)
                    }
                }
                item("tune", t("Automatic"), t("Let Android choose the best output"), chosen == -1) { chosen = -1; route(null) }
                devices.forEach { d -> item(audioIcon(d), deviceLabel(d), audioKind(d), chosen == d.id) { chosen = d.id; route(d) } }
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pSoft).padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon("info", null, Modifier.size(20.dp), tint = pFg2)
                Text(
                    if (lostPolicy == 1) t("If a device disconnects, the video will keep playing. Change this in Settings → Playback.") else t("If a device disconnects, the video will pause. Change this in Settings → Playback."),
                    color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                )
            }
            Box(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(16.dp)).background(cs.primary).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Text(t("Done"), color = cs.onPrimary, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

internal fun audioIcon(d: AudioDeviceInfo?): String = when {
    d == null -> "speaker"
    isBt(d) -> "bluetooth"
    d.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "speaker"
    d.type == AudioDeviceInfo.TYPE_HDMI -> "devices"
    else -> "headphones"
}

internal fun audioKind(d: AudioDeviceInfo): String = when {
    isBt(d) -> "Bluetooth"
    d.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || d.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> t("Built in")
    d.type == AudioDeviceInfo.TYPE_USB_DEVICE || d.type == AudioDeviceInfo.TYPE_USB_HEADSET -> "USB"
    d.type == AudioDeviceInfo.TYPE_HDMI -> "HDMI"
    else -> t("Wired")
}

/** Material 3 Expressive seek bar: a wavy track that ripples while playing, flattens when paused or dragged, with a pill handle. */
@Composable
private fun Scrubber(playing: Boolean, value: () -> Float, onChange: (Float) -> Unit, onFinish: (Float) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val lowRam = LocalLowRam.current
    var w by remember { mutableFloatStateOf(1f) }
    var last by remember { mutableFloatStateOf(0f) }
    var drag by remember { mutableStateOf(false) }
    val handleW by animateDpAsState(if (drag) 2.dp else 4.dp, label = "handleW")
    val amp by animateFloatAsState(if (playing && !drag && !lowRam) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "wave")
    var phase by remember { mutableFloatStateOf(0f) }
    // On low-RAM devices, skip the per-frame wave loop to keep playback silky smooth
    LaunchedEffect(playing, drag, lowRam) {
        if (lowRam) return@LaunchedEffect
        var t0 = 0L
        while ((playing && !drag) || amp > 0.005f) { withFrameNanos { n -> if (t0 != 0L) phase += (n - t0) / 1e9f * 6f; t0 = n } }
    }
    val trackC = pTrack
    fun upd(x: Float) { last = (x / w).coerceIn(0f, 1f); onChange(last) }
    Box(
        modifier.height(32.dp).onSizeChanged { w = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) { detectTapGestures { o -> upd(o.x); onFinish(last) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> drag = true; upd(o.x) },
                    onDragEnd = { drag = false; onFinish(last) },
                    onDragCancel = { drag = false; onFinish(last) },
                ) { c, _ -> c.consume(); upd(c.position.x) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Material 3 Expressive style: the wave amplitude animates between wavy and flat
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            val sw = 4.dp.toPx()
            val cy = size.height / 2f
            val px = value().coerceIn(0f, 1f) * size.width
            val a = amp * 2.5.dp.toPx()
            val lam = 36.dp.toPx()
            val gap = 6.dp.toPx() + sw / 2f + handleW.toPx() / 2f
            val start = px + gap
            val end = px - gap
            if (start < size.width) drawLine(trackC, Offset(start, cy), Offset(size.width, cy), sw, StrokeCap.Round)
            if (end > 0f) {
                val path = Path().apply {
                    moveTo(0f, cy + a * sin(-phase))
                    var x = 0f
                    while (x < end) { x = minOf(x + 3f, end); lineTo(x, cy + a * sin(2f * PI.toFloat() * x / lam - phase)) }
                }
                drawPath(path, cs.primary, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset((value().coerceIn(0f, 1f) * w - handleW.toPx() / 2f).roundToInt(), 0) }
                .size(handleW.coerceAtLeast(1.dp), 24.dp).clip(RoundedCornerShape(50)).background(cs.primary),
        )
    }
}


@Composable
private fun QueuePanel(
    queue: List<Video>, video: Video, prefs: Prefs, shuffle: Boolean, autoNext: Boolean,
    modifier: Modifier, onShuffle: () -> Unit, onAuto: () -> Unit, onPick: (Video) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val idx = queue.indexOfFirst { it.id == video.id }
    val upcoming = if (idx >= 0) queue.drop(idx + 1) else queue
    val earlier = if (idx > 0) queue.take(idx) else emptyList()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Toggle("shuffle", t("Shuffle"), shuffle, Modifier.weight(1f), onShuffle)
            Toggle("skip_next", t("Autoplay"), autoNext, Modifier.weight(1f), onAuto)
        }
        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (idx >= 0) item(key = "hero") {
                val th = rememberThumb(video)
                val pr = prefs.progress[video.uri.toString()]
                val f = if (pr != null && pr.dur > 0) (pr.pos.toFloat() / pr.dur).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(24.dp)).background(pSoft2).clickable { onPick(video) }) {
                    if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon("movie", null, Modifier.align(Alignment.Center).size(40.dp), tint = pFg)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)), startY = 120f)))
                    Row(
                        Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(50)).background(cs.primary).padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon("play_arrow", null, Modifier.size(16.dp), tint = cs.onPrimary)
                        Text(t("Now playing"), color = cs.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(video.name, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        Text(t("{0} of {1} · {2}", idx + 1, queue.size, fmt(video.dur)), color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (f > 0.01f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(cs.primary))
                    }
                }
            }
            item(key = "h_up") {
                Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t("Up next"), color = pFg, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    if (upcoming.isNotEmpty()) Text("${upcoming.size}", color = cs.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clip(RoundedCornerShape(50)).background(cs.primary).padding(horizontal = 8.dp, vertical = 2.dp))
                    Spacer(Modifier.weight(1f))
                    if (upcoming.isNotEmpty()) Text(t("{0} left", fmt(upcoming.sumOf { it.dur })), color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (upcoming.isEmpty()) item(key = "end") {
                Text(t("This is the last video in the queue"), color = pFg2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(pSoft).padding(18.dp))
            }
            itemsIndexed(upcoming, key = { _, q -> "u${q.id}" }) { i, q -> QRow(q, idx + 2 + i, i == 0, prefs, false, onPick) }
            if (earlier.isNotEmpty()) {
                item(key = "h_prev") {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Played"), color = pFg2, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                        Text("${earlier.size}", color = pFg3, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                itemsIndexed(earlier, key = { _, q -> "e${q.id}" }) { i, q -> QRow(q, i + 1, false, prefs, true, onPick) }
            }
        }
    }
}

@Composable
private fun QRow(q: Video, n: Int, next: Boolean, prefs: Prefs, dim: Boolean, onPick: (Video) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val th = rememberThumb(q)
    val pr = prefs.progress[q.uri.toString()]
    val f = if (pr != null && pr.dur > 0) (pr.pos.toFloat() / pr.dur).coerceIn(0f, 1f) else 0f
    Row(
        Modifier.fillMaxWidth().graphicsLayer { alpha = if (dim) 0.6f else 1f }.clip(RoundedCornerShape(20.dp))
            .background(if (next) cs.primary.copy(alpha = 0.18f) else pSoft).clickable { onPick(q) }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("$n", color = if (next) cs.primary else pFg3, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.width(20.dp))
        Box(Modifier.size(width = 96.dp, height = 54.dp).clip(RoundedCornerShape(14.dp)).background(pSoft2), contentAlignment = Alignment.Center) {
            if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Icon("movie", null, Modifier.size(22.dp), tint = pFg)
            Text(
                fmt(q.dur), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.65f)).padding(horizontal = 5.dp, vertical = 1.dp),
            )
            if (f > 0.01f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.45f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(cs.primary))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(q.name, color = pFg, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (next) Text("NEXT", color = cs.onPrimary, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clip(RoundedCornerShape(50)).background(cs.primary).padding(horizontal = 7.dp, vertical = 2.dp))
                Text(fmtSize(q.size), color = pFg2, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** "Up next": counts down (Settings → Playback), then plays the next video. Cancel goes back to the normal controls. */
@Composable
private fun UpNext(v: Video, total: Int, onPlay: () -> Unit, onCancel: () -> Unit) {
    val p = remember { Animatable(0f) }
    val playNow by rememberUpdatedState(onPlay)
    LaunchedEffect(v.id) { p.animateTo(1f, tween(total * 1000, easing = LinearEasing)); playNow() }
    val secs = kotlin.math.ceil((1f - p.value) * total).toInt().coerceIn(1, total)
    val th = rememberThumb(v)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 28.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth > maxHeight
        val align = if (wide) TextAlign.Start else TextAlign.Center
        val thumb: @Composable (Modifier) -> Unit = { m ->
            Box(m.clip(RoundedCornerShape(28.dp)).background(Color(0xFF1E1E1E))) {
                if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Color(0x73000000)))
                Box(Modifier.align(Alignment.Center).size(if (wide) 96.dp else 120.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.CircularProgressIndicator(progress = { 1f - p.value }, modifier = Modifier.fillMaxSize(), color = Color.White, trackColor = Color(0x40FFFFFF), strokeWidth = 8.dp)
                    Text("$secs", fontSize = if (wide) 38.sp else 48.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }
        }
        val info: @Composable () -> Unit = {
            Text(t("Up next").uppercase(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary, letterSpacing = 2.sp, textAlign = align)
            Text(v.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = align)
            Text(t("Playing in {0}s", secs), style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.7f), textAlign = align)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                androidx.compose.material3.OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(56.dp)) { Text(t("Cancel"), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                androidx.compose.material3.Button(onClick = onPlay, modifier = Modifier.weight(1f).height(56.dp)) { Text(t("Play now"), fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }
        if (wide) Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
            thumb(Modifier.weight(1.15f).aspectRatio(16f / 9f))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.Start) { info() }
        } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)) {
            thumb(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
            Spacer(Modifier.height(6.dp))
            info()
        }
    }
}


