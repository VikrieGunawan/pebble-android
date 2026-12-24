package com.pebble.player.ui

import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Tracks
import com.pebble.player.data.Prefs
import com.pebble.player.data.Video
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Clean 10-foot volume / brightness HUD shown near the top edge on TV. */
@Composable
internal fun TvPlayerHud(icon: String, value: Float, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xD60D0A18))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(if (icon == "volume_up" && value <= 0f) "volume_off" else icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
        LinearProgressIndicator(
            progress = { value.coerceIn(0f, 1f) },
            modifier = Modifier.width(150.dp).height(7.dp).clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = Color.White.copy(alpha = 0.22f),
            drawStopIndicator = {},
        )
        Text("${(value * 100).roundToInt()}%", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

/** Clean 10-foot fast-playback speed pill shown while holding speed boost. */
@Composable
internal fun TvBoostPill(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xD60D0A18))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon("speed", null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}

/** Dedicated Android TV Up Next overlay with smooth countdown ring and remote-focusable buttons. */
@Composable
internal fun TvUpNext(v: Video, total: Int, onPlay: () -> Unit, onCancel: () -> Unit) {
    val p = remember { Animatable(0f) }
    val playNow by rememberUpdatedState(onPlay)
    val playFocus = remember { FocusRequester() }
    LaunchedEffect(v.id) {
        runCatching { playFocus.requestFocus() }
        p.animateTo(1f, tween(total * 1000, easing = LinearEasing))
        playNow()
    }
    val secs = ceil((1f - p.value) * total).toInt().coerceIn(1, total)
    val th = rememberThumb(v)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF007050E))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .padding(horizontal = 56.dp, vertical = 40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(42.dp),
        ) {
            Box(
                Modifier
                    .weight(1.1f)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF1A1628))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { 1f - p.value },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        strokeWidth = 7.dp,
                    )
                    Text("$secs", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    t("Up next").uppercase(),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                )
                Text(
                    v.name,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    t("Playing in {0}s", secs),
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvActionPill(
                        text = t("Play now"),
                        icon = "play_arrow",
                        primary = true,
                        modifier = Modifier.focusRequester(playFocus),
                        height = 54.dp,
                        onClick = onPlay,
                    )
                    TvActionPill(t("Cancel"), "close", height = 54.dp, onClick = onCancel)
                }
            }
        }
    }
}

/**
 * Full 10-foot Leanback Android TV video player controls.
 * Designed with sleek top/bottom cinema gradients, large readable metadata,
 * remote-friendly seek bar (Left/Right scrubs while focused), big transport row,
 * and cleanly spaced tool pills using exact in-app icons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TvPlayerControls(
    video: Video,
    isPlaying: Boolean,
    ended: Boolean,
    repMode: Int,
    autoNext: Boolean,
    shuffle: Boolean,
    queueSize: Int,
    hasPrev: Boolean,
    hasNext: Boolean,
    skipSecs: Int,
    panel: String?,
    speed: Float,
    subsOn: Boolean,
    sleepActive: Boolean,
    pos: Long,
    dur: Long,
    fraction: Float,
    padEnd: Dp,
    onClose: () -> Unit,
    onTogglePanel: (String) -> Unit,
    onPrev: () -> Unit,
    onSkipBack: () -> Unit,
    onPlayPauseOrReplay: () -> Unit,
    onSkipForward: () -> Unit,
    onNext: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onCycleRepeat: () -> Unit,
    onKeepAlive: () -> Unit,
) {
    val replay = ended && repMode == 0 && (!autoNext || (if (shuffle) queueSize > 1 else !hasNext))
    val playFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { playFocus.requestFocus() }
    }

    Box(Modifier.fillMaxSize().padding(end = padEnd)) {
        // Sleek cinema top scrim + header.
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.86f),
                        0.68f to Color.Black.copy(alpha = 0.42f),
                        1f to Color.Transparent,
                    ),
                )
                .padding(horizontal = 42.dp, vertical = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            TvRoundBtn("arrow_back", t("Back"), size = 50.dp) {
                onKeepAlive()
                onClose()
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    video.name,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (video.res.isNotBlank()) TvMetaTag(video.res)
                    if (video.folder.isNotBlank()) TvMetaTag(video.folder)
                    if (speed != 1f) TvMetaTag(fmtSpeed(speed))
                    if (sleepActive) TvMetaTag(t("Sleep timer"))
                }
            }
            TvToolPill(
                icon = "queue_music",
                label = t("Queue"),
                active = panel == "queue",
            ) { onTogglePanel("queue") }
        }

        // Sleek cinema bottom scrim + seek bar + transport + tool pills.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.28f to Color.Black.copy(alpha = 0.56f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                )
                .padding(horizontal = 42.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Focusable TV progress & scrub bar (Left/Right jumps by skipSecs when focused).
            TvSeekBar(
                pos = pos,
                dur = dur,
                fraction = fraction,
                skipSecs = skipSecs,
                onSeekBy = {
                    onKeepAlive()
                    onSeekBy(it)
                },
                onTogglePlay = {
                    onKeepAlive()
                    onPlayPauseOrReplay()
                },
            )

            // Big 10-foot transport controls centered cleanly.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvRoundBtn("skip_previous", t("Previous"), size = 50.dp, enabled = hasPrev) {
                    onKeepAlive()
                    onPrev()
                }
                TvRoundBtn("skip_b:$skipSecs", t("Back"), size = 56.dp) {
                    onKeepAlive()
                    onSkipBack()
                }
                TvPlayBtn(
                    icon = if (replay) "restart_alt" else if (isPlaying) "pause" else "play_arrow",
                    desc = if (replay) t("Replay") else t("Play or pause"),
                    modifier = Modifier.focusRequester(playFocus),
                ) {
                    onKeepAlive()
                    onPlayPauseOrReplay()
                }
                TvRoundBtn("skip_f:$skipSecs", t("Forward"), size = 56.dp) {
                    onKeepAlive()
                    onSkipForward()
                }
                TvRoundBtn("skip_next", t("Next"), size = 50.dp, enabled = hasNext) {
                    onKeepAlive()
                    onNext()
                }
            }

            // Tool pills row wrapped smoothly so translated labels never clip or truncate.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TvToolPill("graphic_eq", t("Audio"), panel == "audio") { onTogglePanel("audio") }
                TvToolPill("speed", if (speed == 1f) t("Speed") else fmtSpeed(speed), panel == "speed" || speed != 1f) { onTogglePanel("speed") }
                TvToolPill("closed_caption", t("Subtitles"), panel == "subs" || subsOn) { onTogglePanel("subs") }
                TvToolPill(
                    icon = if (repMode == 1) "repeat_one" else "repeat",
                    label = when (repMode) { 1 -> t("Repeat one"); 2 -> t("Repeat all"); else -> t("Repeat") },
                    active = repMode != 0,
                ) {
                    onKeepAlive()
                    onCycleRepeat()
                }
                TvToolPill("aspect_ratio", t("Video ratio"), panel == "ratio") { onTogglePanel("ratio") }
                TvToolPill("timer", t("Sleep timer"), panel == "sleep" || sleepActive) { onTogglePanel("sleep") }
            }
        }
    }
}

@Composable
private fun TvSeekBar(
    pos: Long,
    dur: Long,
    fraction: Float,
    skipSecs: Int,
    onSeekBy: (Long) -> Unit,
    onTogglePlay: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val barH by animateFloatAsState(if (focused) 12f else 7f, tween(if (lowRam) 0 else 130), label = "tvBarH")

    Row(
        Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.nativeKeyEvent.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                when (ev.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        onSeekBy(-skipSecs * 1000L)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        onSeekBy(skipSecs * 1000L)
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        onTogglePlay()
                        true
                    }
                    else -> false
                }
            }
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) Color.White.copy(alpha = 0.1f) else Color.Transparent)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) Color.White else Color.Transparent,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(fmt(pos), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Box(
            Modifier
                .weight(1f)
                .height(20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barH.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (focused) Color.White else accent),
                )
            }
        }
        Text(fmt(dur), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TvPlayBtn(
    icon: String,
    desc: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.12f else 1f,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.68f, stiffness = 420f),
        label = "tvPlayBtnSc",
    )
    val bg by animateColorAsState(if (focused) Color.White else accent, tween(if (lowRam) 0 else 130), label = "tvPlayBtnBg")
    val fg by animateColorAsState(if (focused) Color(0xFF0E0B18) else Color.White, tween(if (lowRam) 0 else 130), label = "tvPlayBtnFg")

    Box(
        modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(CircleShape)
            .background(bg)
            .border(if (focused) 3.dp else 0.dp, if (focused) accent else Color.Transparent, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(38.dp), tint = fg, fill = true)
    }
}

@Composable
private fun TvRoundBtn(
    icon: String,
    desc: String,
    size: Dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && enabled && !lowRam) 1.1f else 1f,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tvRoundBtnSc",
    )
    val bg by animateColorAsState(
        if (focused && enabled) Color.White else Color.White.copy(alpha = 0.14f),
        tween(if (lowRam) 0 else 130),
        label = "tvRoundBtnBg",
    )
    val fg = if (focused && enabled) Color(0xFF0E0B18) else Color.White

    Box(
        Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.35f)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(CircleShape)
            .background(bg)
            .border(
                width = if (focused && enabled) 2.5.dp else 1.dp,
                color = if (focused && enabled) Color.White else Color.White.copy(alpha = 0.16f),
                shape = CircleShape,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(size * 0.48f), tint = fg)
    }
}

@Composable
private fun TvToolPill(
    icon: String,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.05f else 1f,
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvToolPillSc",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused -> Color.White
            active -> accent.copy(alpha = 0.3f)
            else -> Color.White.copy(alpha = 0.1f)
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvToolPillBg",
    )
    val fg by animateColorAsState(
        targetValue = when {
            focused -> Color(0xFF0E0B18)
            active -> Color.White
            else -> Color.White.copy(alpha = 0.9f)
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvToolPillFg",
    )

    Row(
        Modifier
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(50))
            .background(bg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else if (active) accent else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (active && !focused) accent else fg)
        Text(
            label,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/** Right-side translucent Leanback TV panel for playback speed, subtitles, audio, ratio, sleep, and queue. */
@Composable
internal fun TvPlayerPanel(
    shown: String,
    video: Video,
    queue: List<Video>,
    prefs: Prefs,
    am: AudioManager,
    tracks: Tracks,
    speed: Float,
    subs: Boolean,
    subUri: Uri?,
    subName: String,
    assMode: Boolean,
    subSize: Int,
    subBg: Int,
    muted: Boolean,
    boost: Int,
    fit: Int,
    ratio: Float,
    sleepEnd: Long,
    nowMs: Long,
    shuffle: Boolean,
    autoNext: Boolean,
    onClose: () -> Unit,
    onApplySpeed: (Float, Boolean) -> Unit,
    onSubsChange: (Boolean) -> Unit,
    onPickSubFile: () -> Unit,
    onPickTrack: (Tracks.Group) -> Unit,
    onSubSize: (Int) -> Unit,
    onSubBg: (Int) -> Unit,
    onRemoveSub: () -> Unit,
    onMutedChange: (Boolean) -> Unit,
    onBoostChange: (Int) -> Unit,
    onOpenAudioOutput: () -> Unit,
    onApplyFit: (Int) -> Unit,
    onRatioChange: (Float) -> Unit,
    onSleepEnd: (Long) -> Unit,
    onShuffleToggle: () -> Unit,
    onAutoNextToggle: () -> Unit,
    onSelectVideo: (Video) -> Unit,
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(shown) {
        delay(80)
        runCatching { closeFocus.requestFocus() }
    }

    val (pIcon, pTitle, pSub) = when (shown) {
        "speed" -> Triple("speed", t("Playback speed"), if (speed == 1f) t("Normal") else fmtSpeed(speed))
        "subs" -> Triple("closed_caption", t("Subtitles"), if (subUri != null) subName else t("No file loaded"))
        "audio" -> Triple("graphic_eq", t("Audio"), t("Volume and sound"))
        "ratio" -> Triple("aspect_ratio", t("Video ratio"), FITS.getOrElse(fit) { t("Fit") })
        "queue" -> Triple("queue_music", t("Up next"), t("{0} videos", queue.size))
        else -> Triple("timer", t("Sleep timer"), if (sleepEnd > 0) t("Pausing in {0} min", ((sleepEnd - nowMs) / 60000 + 1).coerceAtLeast(1)) else t("Off"))
    }

    Column(
        Modifier
            .fillMaxHeight()
            .width(340.dp)
            .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
            .background(Color(0xF2120E20))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) { Icon(pIcon, null, Modifier.size(22.dp), tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(pTitle, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(pSub, color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier
                    .size(42.dp)
                    .focusRequester(closeFocus)
                    .tvFocusRing(CircleShape, focusedColor = Color.White, focusedWidth = 2.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon("close", t("Close"), Modifier.size(20.dp), tint = Color.White) }
        }

        if (shown == "queue") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvPanelOption("shuffle", t("Shuffle"), shuffle, Modifier.weight(1f)) { onShuffleToggle() }
                TvPanelOption("skip_next", t("Auto next"), autoNext, Modifier.weight(1f)) { onAutoNextToggle() }
            }
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(queue, key = { _, q -> q.id }) { i, q ->
                    val isCur = q.id == video.id
                    TvPanelOption(
                        icon = if (isCur) "play_arrow" else "movie",
                        label = "${i + 1}. ${q.name}",
                        selected = isCur,
                        trailing = fmt(q.dur),
                        onClick = { onSelectVideo(q) },
                    )
                }
            }
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (shown) {
                    "speed" -> {
                        PRESETS.forEach { sp ->
                            TvPanelOption("speed", fmtSpeed(sp), abs(sp - speed) < 0.01f) {
                                onApplySpeed(sp, true)
                            }
                        }
                    }
                    "subs" -> {
                        TvPanelOption("closed_caption", t("Show subtitles"), subs, trailing = if (subs) t("On") else t("Off")) {
                            onSubsChange(!subs)
                        }
                        TvPanelOption("upload_file", t("Load subtitle file"), false, trailing = "SRT/VTT/ASS") {
                            onPickSubFile()
                        }
                        val textTr = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                        if (textTr.isNotEmpty()) {
                            TvPanelHeader(t("Subtitle tracks"))
                            textTr.forEachIndexed { i, g ->
                                TvPanelOption("subtitles", trackLabel(g.getTrackFormat(0), i, t("Subtitle")), g.isSelected) {
                                    onPickTrack(g)
                                }
                            }
                        }
                        if (!assMode) {
                            TvPanelHeader(t("Text size"))
                            listOf(t("Small"), t("Medium"), t("Large"), "XL").forEachIndexed { i, label ->
                                TvPanelOption("format_size", label, subSize == i) { onSubSize(i) }
                            }
                            TvPanelHeader(t("Background"))
                            listOf(t("None"), t("Soft"), t("Solid")).forEachIndexed { i, label ->
                                TvPanelOption("palette", label, subBg == i) { onSubBg(i) }
                            }
                        } else {
                            Text(
                                t("Styled by the .ass file: its own colors, size and position"),
                                color = Color.White.copy(alpha = 0.68f),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                        if (subUri != null) {
                            TvPanelOption("delete", t("Remove subtitles"), false) { onRemoveSub() }
                        }
                    }
                    "audio" -> {
                        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        var vol by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol) }
                        TvPanelOption(if (muted) "volume_off" else "volume_up", if (muted) t("Muted") else t("Mute"), muted, trailing = "${(vol * 100).roundToInt()}%") {
                            onMutedChange(!muted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvPanelOption("remove", t("Volume") + " −", false, Modifier.weight(1f)) {
                                val next = (am.getStreamVolume(AudioManager.STREAM_MUSIC) - 1).coerceIn(0, maxVol)
                                am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                vol = next.toFloat() / maxVol
                            }
                            TvPanelOption("add", t("Volume") + " +", false, Modifier.weight(1f)) {
                                val next = (am.getStreamVolume(AudioManager.STREAM_MUSIC) + 1).coerceIn(0, maxVol)
                                am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                vol = next.toFloat() / maxVol
                            }
                        }
                        TvPanelHeader(t("Volume boost"))
                        listOf(t("Off"), "+3 dB", "+6 dB", "+9 dB").forEachIndexed { i, label ->
                            TvPanelOption("equalizer", label, boost == i) { onBoostChange(i) }
                        }
                        val aTr = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                        if (aTr.size > 1) {
                            TvPanelHeader(t("Audio tracks"))
                            aTr.forEachIndexed { i, g ->
                                TvPanelOption("music_note", trackLabel(g.getTrackFormat(0), i, t("Track")), g.isSelected) {
                                    onPickTrack(g)
                                }
                            }
                        }
                        TvPanelOption("headphones", t("Audio output"), false, trailing = "›") { onOpenAudioOutput() }
                    }
                    "ratio" -> {
                        TvPanelHeader(t("Scaling"))
                        FITS.forEachIndexed { i, label ->
                            TvPanelOption("aspect_ratio", label, fit == i) { onApplyFit(i) }
                        }
                        TvPanelHeader(t("Aspect ratio"))
                        RATIOS.forEach { (r, label) ->
                            TvPanelOption("crop", label, abs(r - ratio) < 0.01f) { onRatioChange(r) }
                        }
                    }
                    else -> {
                        TvPanelHeader(t("Pause playback after"))
                        listOf(0, 15, 30, 45, 60, 90).forEach { m ->
                            val label = if (m == 0) t("Off") else t("{0} min", m)
                            TvPanelOption("timer", label, m == 0 && sleepEnd == 0L) {
                                onSleepEnd(if (m == 0) 0L else SystemClock.elapsedRealtime() + m * 60000L)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvPanelHeader(text: String) {
    Text(
        text.uppercase(),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
    )
}

@Composable
private fun TvPanelOption(
    icon: String,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            focused -> Color.White
            selected -> accent.copy(alpha = 0.28f)
            else -> Color.White.copy(alpha = 0.07f)
        },
        animationSpec = tween(if (lowRam) 0 else 120),
        label = "tvPOptBg",
    )
    val fg = when {
        focused -> Color(0xFF0E0B18)
        else -> Color.White
    }

    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White else if (selected) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = if (focused) accent else if (selected) accent else Color.White.copy(alpha = 0.85f))
        Text(
            label,
            color = fg,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                trailing,
                color = if (focused) accent else Color.White.copy(alpha = 0.72f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        } else if (selected) {
            Icon("check", null, Modifier.size(18.dp), tint = if (focused) accent else accent)
        }
    }
}
