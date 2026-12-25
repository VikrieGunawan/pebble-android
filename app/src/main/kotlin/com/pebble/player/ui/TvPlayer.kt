package com.pebble.player.ui

import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
            .background(Color(0xDC0D0A18))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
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
            .background(Color(0xDC0D0A18))
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon("speed", null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Text(label, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
    }
}

/** Dedicated Android TV Up Next overlay with large thumbnail, countdown ring, and remote-focusable buttons. */
@Composable
internal fun TvUpNext(v: Video, total: Int, onPlay: () -> Unit, onCancel: () -> Unit) {
    val p = remember { Animatable(0f) }
    val playNow by rememberUpdatedState(onPlay)
    val playFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val accent = MaterialTheme.colorScheme.primary
    LaunchedEffect(v.id) {
        delay(60)
        runCatching { playFocus.requestFocus() }
        p.animateTo(1f, tween(total * 1000, easing = LinearEasing))
        playNow()
    }
    val secs = ceil((1f - p.value) * total).toInt().coerceIn(1, total)
    val th = rememberThumb(v)

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xF2080610))
            .tvClickable { }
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
                    .weight(1.12f)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF1A1628))
                    .border(2.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))
                Box(Modifier.size(106.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { 1f - p.value },
                        modifier = Modifier.fillMaxSize(),
                        color = accent,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        strokeWidth = 7.dp,
                    )
                    Text("$secs", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
                }
                if (v.dur > 0) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(fmt(v.dur), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    t("Up next").uppercase(),
                    color = accent,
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
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    TvActionPill(
                        text = t("Play now"),
                        icon = "play_arrow",
                        primary = true,
                        modifier = Modifier
                            .focusRequester(playFocus)
                            .focusProperties { right = cancelFocus },
                        height = 54.dp,
                        onClick = onPlay,
                    )
                    TvActionPill(
                        text = t("Cancel"),
                        icon = "close",
                        modifier = Modifier
                            .focusRequester(cancelFocus)
                            .focusProperties { left = playFocus },
                        height = 54.dp,
                        onClick = onCancel,
                    )
                }
            }
        }
    }
}

/**
 * Full 10-foot Leanback Android TV video player controls with an explicit 2D D-pad focus graph.
 * Focus never wanders off-screen or disappears, every focus move keeps the overlay alive,
 * and closing a sub-panel smoothly restores focus to the main play/pause control.
 */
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

    val backReq = remember { FocusRequester() }
    val queueReq = remember { FocusRequester() }
    val seekReq = remember { FocusRequester() }
    val prevReq = remember { FocusRequester() }
    val skipBReq = remember { FocusRequester() }
    val playReq = remember { FocusRequester() }
    val skipFReq = remember { FocusRequester() }
    val nextReq = remember { FocusRequester() }
    val toolReqs = remember { List(6) { FocusRequester() } }

    var prevPanel by remember { mutableStateOf(panel) }
    LaunchedEffect(Unit) {
        delay(60)
        if (panel == null) runCatching { playReq.requestFocus() }
    }
    LaunchedEffect(panel) {
        if (prevPanel != null && panel == null) {
            delay(80)
            runCatching { playReq.requestFocus() }
        }
        prevPanel = panel
    }

    Box(Modifier.fillMaxSize().padding(end = padEnd)) {
        // Sleek cinema top scrim + header.
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.88f),
                        0.68f to Color.Black.copy(alpha = 0.44f),
                        1f to Color.Transparent,
                    ),
                )
                .padding(horizontal = 42.dp, vertical = 26.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            TvRoundBtn(
                icon = "arrow_back",
                desc = t("Back"),
                size = 50.dp,
                modifier = Modifier
                    .focusRequester(backReq)
                    .focusProperties {
                        right = queueReq
                        down = seekReq
                        up = FocusRequester.Cancel
                        left = FocusRequester.Cancel
                    },
                onFocused = onKeepAlive,
            ) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (video.res.isNotBlank()) TvPlayerMetaChip(video.res)
                    if (video.folder.isNotBlank()) TvPlayerMetaChip(video.folder)
                    if (speed != 1f) TvPlayerMetaChip(fmtSpeed(speed), accent = true)
                    if (sleepActive) TvPlayerMetaChip(t("Sleep timer"), accent = true)
                }
            }
            TvToolPill(
                icon = "queue_music",
                label = t("Queue"),
                active = panel == "queue",
                modifier = Modifier
                    .focusRequester(queueReq)
                    .focusProperties {
                        left = backReq
                        down = seekReq
                        up = FocusRequester.Cancel
                        right = FocusRequester.Cancel
                    },
                onFocused = onKeepAlive,
            ) {
                onKeepAlive()
                onTogglePanel("queue")
            }
        }

        // Sleek cinema bottom scrim + seek bar + transport + single deterministic tool row.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.28f to Color.Black.copy(alpha = 0.58f),
                        1f to Color.Black.copy(alpha = 0.94f),
                    ),
                )
                .padding(horizontal = 42.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Focusable TV progress & scrub bar (Left/Right jumps by skipSecs when focused).
            TvSeekBar(
                pos = pos,
                dur = dur,
                fraction = fraction,
                skipSecs = skipSecs,
                modifier = Modifier
                    .focusRequester(seekReq)
                    .focusProperties {
                        up = backReq
                        down = playReq
                    },
                onFocused = onKeepAlive,
                onSeekBy = {
                    onKeepAlive()
                    onSeekBy(it)
                },
                onTogglePlay = {
                    onKeepAlive()
                    onPlayPauseOrReplay()
                },
            )

            // Big 10-foot transport controls with explicit horizontal & vertical wiring.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvRoundBtn(
                    icon = "skip_previous",
                    desc = t("Previous"),
                    size = 50.dp,
                    enabled = hasPrev,
                    modifier = Modifier
                        .focusRequester(prevReq)
                        .focusProperties {
                            left = FocusRequester.Cancel
                            right = skipBReq
                            up = seekReq
                            down = toolReqs[0]
                        },
                    onFocused = onKeepAlive,
                ) {
                    onKeepAlive()
                    onPrev()
                }
                TvRoundBtn(
                    icon = "skip_b:$skipSecs",
                    desc = t("Back"),
                    size = 56.dp,
                    modifier = Modifier
                        .focusRequester(skipBReq)
                        .focusProperties {
                            left = if (hasPrev) prevReq else FocusRequester.Cancel
                            right = playReq
                            up = seekReq
                            down = toolReqs[1]
                        },
                    onFocused = onKeepAlive,
                ) {
                    onKeepAlive()
                    onSkipBack()
                }
                TvPlayBtn(
                    icon = if (replay) "restart_alt" else if (isPlaying) "pause" else "play_arrow",
                    desc = if (replay) t("Replay") else t("Play or pause"),
                    modifier = Modifier
                        .focusRequester(playReq)
                        .focusProperties {
                            left = skipBReq
                            right = skipFReq
                            up = seekReq
                            down = toolReqs[2]
                        },
                    onFocused = onKeepAlive,
                ) {
                    onKeepAlive()
                    onPlayPauseOrReplay()
                }
                TvRoundBtn(
                    icon = "skip_f:$skipSecs",
                    desc = t("Forward"),
                    size = 56.dp,
                    modifier = Modifier
                        .focusRequester(skipFReq)
                        .focusProperties {
                            left = playReq
                            right = if (hasNext) nextReq else FocusRequester.Cancel
                            up = seekReq
                            down = toolReqs[3]
                        },
                    onFocused = onKeepAlive,
                ) {
                    onKeepAlive()
                    onSkipForward()
                }
                TvRoundBtn(
                    icon = "skip_next",
                    desc = t("Next"),
                    size = 50.dp,
                    enabled = hasNext,
                    modifier = Modifier
                        .focusRequester(nextReq)
                        .focusProperties {
                            left = skipFReq
                            right = FocusRequester.Cancel
                            up = seekReq
                            down = toolReqs[4]
                        },
                    onFocused = onKeepAlive,
                ) {
                    onKeepAlive()
                    onNext()
                }
            }

            // Deterministic horizontal tool pill row (scrolls safely on narrower 720p screens).
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tools = listOf(
                    Triple("graphic_eq", t("Audio"), panel == "audio") to { onTogglePanel("audio") },
                    Triple("speed", if (speed == 1f) t("Speed") else fmtSpeed(speed), panel == "speed" || speed != 1f) to { onTogglePanel("speed") },
                    Triple("closed_caption", t("Subtitles"), panel == "subs" || subsOn) to { onTogglePanel("subs") },
                    Triple(
                        if (repMode == 1) "repeat_one" else "repeat",
                        when (repMode) { 1 -> t("Repeat one"); 2 -> t("Repeat all"); else -> t("Repeat") },
                        repMode != 0,
                    ) to { onCycleRepeat() },
                    Triple("aspect_ratio", t("Video ratio"), panel == "ratio") to { onTogglePanel("ratio") },
                    Triple("timer", t("Sleep timer"), panel == "sleep" || sleepActive) to { onTogglePanel("sleep") },
                )
                tools.forEachIndexed { idx, (meta, action) ->
                    val (ic, lbl, act) = meta
                    TvToolPill(
                        icon = ic,
                        label = lbl,
                        active = act,
                        modifier = Modifier
                            .focusRequester(toolReqs[idx])
                            .focusProperties {
                                left = if (idx > 0) toolReqs[idx - 1] else FocusRequester.Cancel
                                right = if (idx < tools.lastIndex) toolReqs[idx + 1] else FocusRequester.Cancel
                                up = playReq
                                down = FocusRequester.Cancel
                            },
                        onFocused = onKeepAlive,
                    ) {
                        onKeepAlive()
                        action()
                    }
                }
            }
        }
    }
}

@Composable
private fun TvPlayerMetaChip(text: String, accent: Boolean = false) {
    val pri = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (accent) pri.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f))
            .border(1.dp, if (accent) pri.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(text, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun TvSeekBar(
    pos: Long,
    dur: Long,
    fraction: Float,
    skipSecs: Int,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onTogglePlay: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val barH by animateFloatAsState(if (focused) 11f else 7f, tween(if (lowRam) 0 else 130), label = "tvBarH")

    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { st ->
                val now = st.isFocused || st.hasFocus
                focused = now
                if (now) onFocused()
            }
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
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(18.dp),
                accent = accent,
                idleBorder = Color.Transparent,
                borderWidth = 2.dp,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(fmt(pos), color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Box(
            Modifier
                .weight(1f)
                .height(22.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(barH.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(accent),
                )
            }
        }
        Text(fmt(dur), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TvPlayBtn(
    icon: String,
    desc: String,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit,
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
    val fg by animateColorAsState(if (focused) accent else Color.White, tween(if (lowRam) 0 else 130), label = "tvPlayBtnFg")

    Box(
        modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { st ->
                val now = st.isFocused || st.hasFocus
                focused = now
                if (now) onFocused()
            }
            .clip(CircleShape)
            .background(bg)
            .tvFocusHalo(focused = focused, shape = CircleShape, accent = accent, idleBorder = Color.Transparent, borderWidth = 3.5.dp)
            .tvClickable(onClick = onClick),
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
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && enabled && !lowRam) 1.1f else 1f,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "tvRoundBtnSc",
    )
    val bg by animateColorAsState(
        if (focused && enabled) accent else Color.White.copy(alpha = 0.14f),
        tween(if (lowRam) 0 else 130),
        label = "tvRoundBtnBg",
    )

    Box(
        modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.32f)
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { st ->
                val now = st.isFocused || st.hasFocus
                focused = now
                if (now) onFocused()
            }
            .clip(CircleShape)
            .background(bg)
            .tvFocusHalo(
                focused = focused && enabled,
                shape = CircleShape,
                accent = accent,
                idleBorder = Color.White.copy(alpha = 0.18f),
                borderWidth = 2.5.dp,
            )
            .tvClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(size * 0.48f), tint = Color.White)
    }
}

@Composable
private fun TvToolPill(
    icon: String,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onFocused: () -> Unit = {},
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
            focused -> accent
            active -> accent.copy(alpha = 0.32f)
            else -> Color.White.copy(alpha = 0.12f)
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvToolPillBg",
    )

    Row(
        modifier
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { st ->
                val now = st.isFocused || st.hasFocus
                focused = now
                if (now) onFocused()
            }
            .tvAutoScroll(focused, extraPadDp = 12)
            .clip(RoundedCornerShape(50))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(50),
                accent = accent,
                idleBorder = if (active) accent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f),
                borderWidth = 2.5.dp,
            )
            .tvClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (active && !focused) accent else Color.White)
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * Overhauled right-side cinema-glass Leanback TV panel for:
 * Speed, Audio, Subtitles, Video ratio, Sleep timer, and Up next Queue (WITH 16:9 video thumbnails!).
 */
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
    val accent = MaterialTheme.colorScheme.primary
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(shown) {
        delay(80)
        runCatching { closeFocus.requestFocus() }
    }
    BackHandler { onClose() }

    val sleepMinsLeft = if (sleepEnd > 0L) ((sleepEnd - nowMs) / 60000 + 1).coerceAtLeast(1) else 0L
    val (pIcon, pTitle, pSub) = when (shown) {
        "speed" -> Triple("speed", t("Playback speed"), if (speed == 1f) t("Normal") else fmtSpeed(speed))
        "subs" -> Triple("closed_caption", t("Subtitles"), if (subUri != null) subName else t("No file loaded"))
        "audio" -> Triple("graphic_eq", t("Audio"), t("Volume and sound"))
        "ratio" -> Triple("aspect_ratio", t("Video ratio"), FITS.getOrElse(fit) { t("Fit") })
        "queue" -> Triple("queue_music", t("Up next"), t("{0} videos", queue.size))
        else -> Triple("timer", t("Sleep timer"), if (sleepEnd > 0) t("Pausing in {0} min", sleepMinsLeft) else t("Off"))
    }

    Column(
        Modifier
            .fillMaxHeight()
            .width(390.dp)
            .clip(RoundedCornerShape(topStart = 30.dp, bottomStart = 30.dp))
            .background(Color(0xEE110D1D))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(topStart = 30.dp, bottomStart = 30.dp))
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) { Icon(pIcon, null, Modifier.size(23.dp), tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(pTitle, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(pSub, color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            var closeFocused by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .size(42.dp)
                    .focusRequester(closeFocus)
                    .onFocusChanged { closeFocused = it.isFocused || it.hasFocus }
                    .clip(CircleShape)
                    .background(if (closeFocused) accent else Color.White.copy(alpha = 0.14f))
                    .tvFocusHalo(focused = closeFocused, shape = CircleShape, accent = accent, idleBorder = Color.White.copy(alpha = 0.14f), borderWidth = 2.dp)
                    .tvClickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon("close", t("Close"), Modifier.size(20.dp), tint = Color.White) }
        }

        if (shown == "queue") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvPanelTile("shuffle", t("Shuffle"), shuffle, Modifier.weight(1f)) { onShuffleToggle() }
                TvPanelTile("skip_next", t("Auto next"), autoNext, Modifier.weight(1f)) { onAutoNextToggle() }
            }
            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(queue, key = { _, q -> q.id }) { i, q ->
                    TvQueueVideoCard(
                        v = q,
                        index = i + 1,
                        isCurrent = q.id == video.id,
                        progFrac = prefs.progress[q.uri.toString()]?.let { if (it.dur > 0) (it.pos.toFloat() / it.dur).coerceIn(0f, 1f) else 0f } ?: 0f,
                        onClick = { onSelectVideo(q) },
                    )
                }
            }
        } else {
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (shown) {
                    "speed" -> {
                        // Big live readout card + fine step buttons.
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                fmtSpeed(speed),
                                color = Color.White,
                                fontSize = 38.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            LinearProgressIndicator(
                                progress = { ((speed - 0.25f) / 2.75f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                drawStopIndicator = {},
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TvPanelTile("remove", t("Slower"), false, Modifier.weight(1f)) {
                                    onApplySpeed((speed - 0.05f).coerceAtLeast(0.25f), true)
                                }
                                TvPanelTile("add", t("Faster"), false, Modifier.weight(1f)) {
                                    onApplySpeed((speed + 0.05f).coerceAtMost(3f), true)
                                }
                            }
                        }
                        TvPanelHeader(t("Presets"))
                        TvTwoColGrid(PRESETS) { sp ->
                            TvPanelTile("speed", fmtSpeed(sp), abs(sp - speed) < 0.01f, Modifier.fillMaxWidth()) {
                                onApplySpeed(sp, true)
                            }
                        }
                        TvPanelOption("restart_alt", t("Normal speed"), abs(speed - 1f) < 0.01f) {
                            onApplySpeed(1f, true)
                        }
                    }

                    "audio" -> {
                        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        var vol by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol) }
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(
                                    Modifier.size(48.dp).clip(CircleShape).background(if (muted) accent else Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(if (muted || vol <= 0f) "volume_off" else "volume_up", null, Modifier.size(24.dp), tint = Color.White)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("${(vol * 100).roundToInt()}%", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(if (muted) t("Muted") else t("Volume"), color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            LinearProgressIndicator(
                                progress = { if (muted) 0f else vol.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                color = accent,
                                trackColor = Color.White.copy(alpha = 0.18f),
                                drawStopIndicator = {},
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TvPanelTile(if (muted) "volume_off" else "volume_up", t("Mute"), muted, Modifier.weight(1f)) {
                                    onMutedChange(!muted)
                                }
                                TvPanelTile("remove", "−", false, Modifier.weight(0.75f)) {
                                    val next = (am.getStreamVolume(AudioManager.STREAM_MUSIC) - 1).coerceIn(0, maxVol)
                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    vol = next.toFloat() / maxVol
                                }
                                TvPanelTile("add", "+", false, Modifier.weight(0.75f)) {
                                    val next = (am.getStreamVolume(AudioManager.STREAM_MUSIC) + 1).coerceIn(0, maxVol)
                                    am.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    vol = next.toFloat() / maxVol
                                }
                            }
                        }

                        TvPanelHeader(t("Volume boost"))
                        val boosts = listOf(0 to t("Off"), 1 to "+3 dB", 2 to "+6 dB", 3 to "+9 dB")
                        TvTwoColGrid(boosts) { (i, label) ->
                            TvPanelTile("equalizer", label, boost == i, Modifier.fillMaxWidth()) { onBoostChange(i) }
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
                            val sizes = listOf(0 to t("Small"), 1 to t("Medium"), 2 to t("Large"), 3 to "XL")
                            TvTwoColGrid(sizes) { (i, label) ->
                                TvPanelTile("format_size", label, subSize == i, Modifier.fillMaxWidth()) { onSubSize(i) }
                            }
                            TvPanelHeader(t("Background"))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(t("None"), t("Soft"), t("Solid")).forEachIndexed { i, label ->
                                    TvPanelTile(null, label, subBg == i, Modifier.weight(1f)) { onSubBg(i) }
                                }
                            }
                        } else {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .padding(14.dp),
                            ) {
                                Text(
                                    t("Styled by the .ass file: its own colors, size and position"),
                                    color = Color.White.copy(alpha = 0.72f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        if (subUri != null) {
                            TvPanelOption("delete", t("Remove subtitles"), false) { onRemoveSub() }
                        }
                    }

                    "ratio" -> {
                        TvPanelHeader(t("Scaling"))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FITS.forEachIndexed { i, label ->
                                TvPanelTile(null, label, fit == i, Modifier.weight(1f)) { onApplyFit(i) }
                            }
                        }
                        TvPanelHeader(t("Aspect ratio"))
                        TvTwoColGrid(RATIOS) { (r, label) ->
                            TvPanelTile("crop", label, abs(r - ratio) < 0.01f, Modifier.fillMaxWidth()) { onRatioChange(r) }
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.06f))
                                .padding(12.dp),
                        ) {
                            Text(
                                t("A chosen aspect ratio crops the picture to that frame. Pick Auto to use the video's own shape."),
                                color = Color.White.copy(alpha = 0.68f),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    else -> {
                        if (sleepEnd > 0L) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(accent.copy(alpha = 0.24f))
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon("timer", null, Modifier.size(28.dp), tint = accent)
                                Column(Modifier.weight(1f)) {
                                    Text(t("Sleep timer"), color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                                    Text(t("Pausing in {0} min", sleepMinsLeft), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        TvPanelHeader(t("Pause playback after"))
                        val mins = listOf(0, 15, 30, 45, 60, 90)
                        TvTwoColGrid(mins) { m ->
                            val label = if (m == 0) t("Off") else t("{0} min", m)
                            TvPanelTile("timer", label, m == 0 && sleepEnd == 0L, Modifier.fillMaxWidth()) {
                                onSleepEnd(if (m == 0) 0L else SystemClock.elapsedRealtime() + m * 60000L)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Crisp 16:9 thumbnail queue item restored for Android TV Up Next / Queue panel. */
@Composable
private fun TvQueueVideoCard(
    v: Video,
    index: Int,
    isCurrent: Boolean,
    progFrac: Float,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    val bmp = rememberThumb(v)
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.022f else 1f,
        animationSpec = tween(if (lowRam) 0 else 120),
        label = "tvQueueSc",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused -> accent
            isCurrent -> accent.copy(alpha = 0.24f)
            else -> Color.White.copy(alpha = 0.07f)
        },
        animationSpec = tween(if (lowRam) 0 else 120),
        label = "tvQueueBg",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .tvAutoScroll(focused, extraPadDp = 20)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(18.dp),
                accent = accent,
                idleBorder = if (isCurrent) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.1f),
                borderWidth = 2.dp,
            )
            .tvClickable(onClick = onClick)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .width(104.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF1D192B)),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) {
                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon("movie", null, Modifier.size(24.dp), tint = Color.White.copy(alpha = 0.4f))
            }
            if (isCurrent) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)), contentAlignment = Alignment.Center) {
                    Icon("play_arrow", null, Modifier.size(26.dp), tint = Color.White, fill = true)
                }
            }
            if (v.dur > 0) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 5.dp, bottom = if (progFrac > 0.01f) 6.dp else 4.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(fmt(v.dur), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (progFrac > 0.01f) {
                LinearProgressIndicator(
                    progress = { progFrac },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                    color = if (focused) Color.White else accent,
                    trackColor = Color.White.copy(alpha = 0.28f),
                    drawStopIndicator = {},
                )
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                v.name,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp,
            )
            Text(
                buildString {
                    append("#$index")
                    if (v.res.isNotBlank()) append(" · ${v.res}")
                    if (isCurrent) append(" · ${t("Playing")}")
                },
                color = if (focused) Color.White.copy(alpha = 0.9f) else if (isCurrent) accent else Color.White.copy(alpha = 0.62f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun <T> TvTwoColGrid(
    items: List<T>,
    content: @Composable (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { content(pair[0]) }
                if (pair.size > 1) {
                    Box(Modifier.weight(1f)) { content(pair[1]) }
                } else {
                    Spacer(Modifier.weight(1f))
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
        letterSpacing = 0.9.sp,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
    )
}

@Composable
private fun TvPanelTile(
    icon: String?,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val lowRam = LocalLowRam.current
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(
        targetValue = when {
            focused -> accent
            selected -> accent.copy(alpha = 0.30f)
            else -> Color.White.copy(alpha = 0.08f)
        },
        animationSpec = tween(if (lowRam) 0 else 120),
        label = "tvPTileBg",
    )

    Row(
        modifier
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .tvAutoScroll(focused, extraPadDp = 18)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(16.dp),
                accent = accent,
                idleBorder = if (selected) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.1f),
                borderWidth = 2.dp,
            )
            .tvClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = if (selected && !focused) accent else Color.White)
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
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
            focused -> accent
            selected -> accent.copy(alpha = 0.28f)
            else -> Color.White.copy(alpha = 0.08f)
        },
        animationSpec = tween(if (lowRam) 0 else 120),
        label = "tvPOptBg",
    )

    Row(
        modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .tvAutoScroll(focused, extraPadDp = 18)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(16.dp),
                accent = accent,
                idleBorder = if (selected) accent.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.1f),
                borderWidth = 2.dp,
            )
            .tvClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.size(19.dp), tint = if (selected && !focused) accent else Color.White)
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                trailing,
                color = if (focused) Color.White else Color.White.copy(alpha = 0.76f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        } else if (selected) {
            Icon("check", null, Modifier.size(18.dp), tint = if (focused) Color.White else accent)
        }
    }
}
