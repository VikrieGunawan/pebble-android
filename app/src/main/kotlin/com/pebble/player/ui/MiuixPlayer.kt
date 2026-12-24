package com.pebble.player.ui

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import com.pebble.player.data.Prefs
import com.pebble.player.data.Video
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator as MiuixCircularProgress
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixDivider
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator as MiuixInfiniteProgress
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator as MiuixLinearProgress
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults as MiuixProgressDefaults
import top.yukonga.miuix.kmp.basic.Slider as MiuixSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference as MiuixRadioPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog as MiuixWindowDialog

@Composable
internal fun MiuixBufferingIndicator(modifier: Modifier = Modifier) {
    val mc = MiuixTheme.colorScheme
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0x99000000)),
        contentAlignment = Alignment.Center,
    ) {
        MiuixInfiniteProgress(
            color = mc.primary,
            size = 38.dp,
            strokeWidth = 3.5.dp,
        )
    }
}

@Composable
internal fun MiuixPlayerHud(icon: String, value: Float, modifier: Modifier = Modifier) {
    val mc = MiuixTheme.colorScheme
    MiuixCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        colors = MiuixCardDefaults.defaultColors(color = Color(0xCC121216)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                name = if (icon == "volume_up" && value <= 0f) "volume_off" else icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = mc.primary,
                fill = true,
            )
            MiuixLinearProgress(
                progress = value.coerceIn(0f, 1f),
                modifier = Modifier.width(112.dp),
                height = 6.dp,
                colors = MiuixProgressDefaults.progressIndicatorColors(
                    foregroundColor = mc.primary,
                    backgroundColor = Color(0x40FFFFFF),
                ),
            )
            MiuixText(
                text = "${(value * 100).roundToInt()}%",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
internal fun MiuixBoostPill(speedText: String, modifier: Modifier = Modifier) {
    val mc = MiuixTheme.colorScheme
    MiuixCard(
        modifier = modifier,
        cornerRadius = 22.dp,
        colors = MiuixCardDefaults.defaultColors(color = Color(0xCC121216)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                name = "speed",
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = mc.primary,
                fill = true,
            )
            MiuixText(
                text = speedText,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
internal fun MiuixPlayerControls(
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
    orient: Int,
    panel: String?,
    speed: Float,
    subsOn: Boolean,
    sleepActive: Boolean,
    pos: Long,
    dur: Long,
    scrub: Float?,
    fraction: Float,
    cutV: WindowInsets,
    sideInset: Dp,
    padEnd: Dp,
    onHeadBounds: (Rect) -> Unit,
    onBotBounds: (Rect) -> Unit,
    onClose: () -> Unit,
    onRotate: () -> Unit,
    onTogglePanel: (String) -> Unit,
    onPrev: () -> Unit,
    onSkipBack: () -> Unit,
    onPlayPauseOrReplay: () -> Unit,
    onSkipForward: () -> Unit,
    onNext: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: (Float) -> Unit,
    onCycleRepeat: () -> Unit,
    onEnterPip: () -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val capsuleBg = mc.surfaceContainer.copy(alpha = 0.88f)
    val rim = mc.outline.copy(alpha = 0.22f)
    val playCorner by animateDpAsState(if (isPlaying) 20.dp else 30.dp, label = "miuixPlayCorner")
    var dragFraction by remember { mutableFloatStateOf(fraction) }
    val sliderValue = scrub ?: fraction

    Box(Modifier.fillMaxSize()) {
        // HyperOS top header bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onGloballyPositioned { onHeadBounds(it.boundsInRoot()) }
                .background(Brush.verticalGradient(listOf(pScrim, Color.Transparent)))
                .windowInsetsPadding(cutV)
                .statusBarsPadding()
                .padding(start = 10.dp + sideInset, end = 10.dp + sideInset + padEnd, top = 6.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiuixRoundControl(
                icon = "arrow_back",
                desc = t("Back"),
                size = 40.dp,
                bg = capsuleBg,
                border = rim,
                tint = mc.onSurface,
                modifier = Modifier.testTag("player_back_button"),
                onClick = onClose,
            )
            MiuixCard(
                modifier = Modifier.weight(1f),
                cornerRadius = 18.dp,
                colors = MiuixCardDefaults.defaultColors(color = capsuleBg),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.75.dp, rim, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiuixText(
                        text = video.name,
                        color = mc.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (speed != 1f) {
                        MiuixText(
                            text = fmtSpeed(speed),
                            color = mc.primary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(mc.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(capsuleBg)
                    .border(0.75.dp, rim, RoundedCornerShape(18.dp))
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                MiuixRoundControl(
                    icon = "screen_rotation",
                    desc = t("Rotate"),
                    size = 36.dp,
                    bg = if (orient != 0) mc.primary else Color.Transparent,
                    tint = if (orient != 0) mc.onPrimary else mc.onSurface,
                    modifier = Modifier.testTag("player_rotate_button"),
                    onClick = onRotate,
                )
                MiuixRoundControl(
                    icon = "queue_music",
                    desc = t("Queue"),
                    size = 36.dp,
                    bg = if (panel == "queue") mc.primary else Color.Transparent,
                    tint = if (panel == "queue") mc.onPrimary else mc.onSurface,
                    modifier = Modifier.testTag("player_queue_button"),
                    onClick = { onTogglePanel("queue") },
                )
            }
        }

        // HyperOS center transport controls
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(end = padEnd),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixRoundControl(
                icon = "skip_previous",
                desc = t("Previous"),
                size = 40.dp,
                enabled = hasPrev,
                bg = capsuleBg,
                border = rim,
                tint = mc.onSurface,
                modifier = Modifier.testTag("player_prev_button"),
                onClick = onPrev,
            )
            MiuixRoundControl(
                icon = "skip_b:$skipSecs",
                desc = t("Back"),
                size = 46.dp,
                bg = capsuleBg,
                border = rim,
                tint = mc.onSurface,
                modifier = Modifier.testTag("player_skip_back_button"),
                onClick = onSkipBack,
            )
            val replay = ended && repMode == 0 && (!autoNext || (if (shuffle) queueSize > 1 else !hasNext))
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .tvFocusRing(RoundedCornerShape(playCorner.coerceAtLeast(16.dp)), focusedWidth = 3.dp)
                    .clip(RoundedCornerShape(playCorner.coerceAtLeast(16.dp)))
                    .background(mc.primary)
                    .clickable(onClick = onPlayPauseOrReplay)
                    .testTag("player_play_pause_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    name = if (replay) "restart_alt" else if (isPlaying) "pause" else "play_arrow",
                    contentDescription = if (replay) t("Replay") else t("Play or pause"),
                    modifier = Modifier.size(32.dp),
                    tint = mc.onPrimary,
                    fill = true,
                )
            }
            MiuixRoundControl(
                icon = "skip_f:$skipSecs",
                desc = t("Forward"),
                size = 46.dp,
                bg = capsuleBg,
                border = rim,
                tint = mc.onSurface,
                modifier = Modifier.testTag("player_skip_forward_button"),
                onClick = onSkipForward,
            )
            MiuixRoundControl(
                icon = "skip_next",
                desc = t("Next"),
                size = 40.dp,
                enabled = hasNext,
                bg = capsuleBg,
                border = rim,
                tint = mc.onSurface,
                modifier = Modifier.testTag("player_next_button"),
                onClick = onNext,
            )
        }

        // HyperOS bottom control card with native MIUIX Slider scrubber
        MiuixCard(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onGloballyPositioned { onBotBounds(it.boundsInRoot()) }
                .windowInsetsPadding(cutV)
                .navigationBarsPadding()
                .padding(start = 10.dp + sideInset, end = 10.dp + sideInset + padEnd, bottom = 6.dp),
            cornerRadius = 24.dp,
            colors = MiuixCardDefaults.defaultColors(color = capsuleBg),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, rim, RoundedCornerShape(24.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MiuixText(
                        text = fmt(scrub?.let { (it * dur).toLong() } ?: pos),
                        color = mc.onSurface,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    MiuixSlider(
                        value = sliderValue.coerceIn(0f, 1f),
                        onValueChange = {
                            dragFraction = it
                            onScrubChange(it)
                        },
                        onValueChangeFinished = {
                            onScrubFinish(dragFraction)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_scrubber"),
                        height = 24.dp,
                        colors = MiuixSliderDefaults.sliderColors(
                            foregroundColor = mc.primary,
                            backgroundColor = mc.onSurface.copy(alpha = 0.16f),
                            thumbColor = mc.primary,
                        ),
                    )
                    MiuixText(
                        text = fmt(dur),
                        color = mc.onSurfaceVariantSummary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(mc.surfaceContainerHigh.copy(alpha = 0.9f))
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MiuixToolButton("graphic_eq", t("Audio"), panel == "audio", testTag = "player_audio_button") {
                            onTogglePanel("audio")
                        }
                        MiuixToolButton(
                            icon = "speed",
                            desc = t("Playback speed"),
                            active = panel == "speed" || speed != 1f,
                            badge = if (speed != 1f) fmtSpeed(speed) else null,
                            testTag = "player_speed_button",
                        ) { onTogglePanel("speed") }
                        MiuixToolButton("closed_caption", t("Subtitles"), panel == "subs" || subsOn, testTag = "player_subs_button") {
                            onTogglePanel("subs")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(mc.surfaceContainerHigh.copy(alpha = 0.9f))
                            .padding(horizontal = 3.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MiuixToolButton(
                            icon = if (repMode == 1) "repeat_one" else "repeat",
                            desc = when (repMode) {
                                1 -> t("Repeat one")
                                2 -> t("Repeat all")
                                else -> t("Repeat")
                            },
                            active = repMode != 0,
                            testTag = "player_repeat_button",
                            onClick = onCycleRepeat,
                        )
                        MiuixToolButton("timer", t("Sleep timer"), panel == "sleep" || sleepActive, testTag = "player_sleep_button") {
                            onTogglePanel("sleep")
                        }
                        MiuixToolButton("picture_in_picture_alt", t("Pop-out"), false, testTag = "player_pip_button", onClick = onEnterPip)
                        MiuixToolButton("aspect_ratio", t("Video ratio"), panel == "ratio", testTag = "player_ratio_button") {
                            onTogglePanel("ratio")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MiuixPlayerPanel(
    shown: String,
    land: Boolean,
    maxHeight: Dp,
    cutV: WindowInsets,
    rightInset: Dp,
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
    val mc = MiuixTheme.colorScheme
    val (pIcon, pTitle, pSub) = when (shown) {
        "speed" -> Triple("speed", t("Playback speed"), if (speed == 1f) t("Normal") else fmtSpeed(speed))
        "subs" -> Triple("closed_caption", t("Subtitles"), if (subUri != null) subName else t("No file loaded"))
        "audio" -> Triple("graphic_eq", t("Audio"), t("Volume and sound"))
        "ratio" -> Triple("aspect_ratio", t("Video ratio"), FITS[fit])
        "queue" -> Triple("queue_music", t("Up next"), t("{0} videos", queue.size))
        else -> Triple(
            "timer",
            t("Sleep timer"),
            if (sleepEnd > 0) t("Pausing in {0} min", ((sleepEnd - nowMs) / 60000 + 1).coerceAtLeast(1)) else t("Off"),
        )
    }

    val panelShape = if (land) RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp) else RoundedCornerShape(28.dp)
    val panelMod = (if (land) Modifier.fillMaxHeight().width(316.dp)
    else Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp).heightIn(max = maxHeight * 0.62f))
        .clip(panelShape)
        .background(mc.surface)
        .border(0.75.dp, mc.outline.copy(alpha = 0.2f), panelShape)
        .pointerInput(Unit) { detectTapGestures { } }
        .then(if (land) Modifier.windowInsetsPadding(cutV).statusBarsPadding().navigationBarsPadding().padding(end = rightInset) else Modifier)
        .padding(14.dp)

    Column(modifier = panelMod, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MiuixFilledBadge(pIcon, mc.primary, 40)
            Column(Modifier.weight(1f)) {
                MiuixText(pTitle, color = mc.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MiuixText(pSub, color = mc.onSurfaceVariantSummary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            MiuixRoundControl(
                icon = "close",
                desc = t("Close"),
                size = 36.dp,
                bg = mc.surfaceContainerHigh,
                tint = mc.onSurface,
                modifier = Modifier.testTag("player_panel_close_button"),
                onClick = onClose,
            )
        }
        MiuixDivider()

        if (shown == "queue") {
            MiuixQueuePanel(
                queue = queue,
                video = video,
                prefs = prefs,
                shuffle = shuffle,
                autoNext = autoNext,
                modifier = Modifier.weight(1f, fill = false),
                onShuffle = onShuffleToggle,
                onAuto = onAutoNextToggle,
                onPick = { onClose(); onSelectVideo(it) },
            )
        } else {
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (shown) {
                    "speed" -> {
                        MiuixCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                MiuixText(
                                    text = fmtSpeed(speed),
                                    color = mc.primary,
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MiuixRoundControl(
                                        icon = "remove",
                                        desc = t("Slower"),
                                        size = 40.dp,
                                        bg = mc.surfaceContainerHigh,
                                        tint = mc.onSurface,
                                        onClick = { onApplySpeed(speed - 0.05f, true) },
                                    )
                                    MiuixSlider(
                                        value = speed,
                                        onValueChange = { onApplySpeed((it * 20).roundToInt() / 20f, false) },
                                        valueRange = 0.25f..3f,
                                        onValueChangeFinished = { onApplySpeed(speed, true) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    MiuixRoundControl(
                                        icon = "add",
                                        desc = t("Faster"),
                                        size = 40.dp,
                                        bg = mc.surfaceContainerHigh,
                                        tint = mc.onSurface,
                                        onClick = { onApplySpeed(speed + 0.05f, true) },
                                    )
                                }
                            }
                        }
                        MiuixPanelSection("tune", t("Presets"))
                        MiuixChipGrid(
                            options = PRESETS.map { fmtSpeed(it) },
                            selected = PRESETS.indexOfFirst { abs(it - speed) < 0.01f },
                            columns = 4,
                        ) { onApplySpeed(PRESETS[it], true) }
                        MiuixPanelActionButton("restart_alt", t("Normal speed"), primary = speed != 1f) {
                            onApplySpeed(1f, true)
                        }
                    }

                    "subs" -> {
                        MiuixCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSubsChange(!subs) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                MiuixFilledBadge("closed_caption", mc.primary, 34)
                                MiuixText(
                                    text = t("Show subtitles"),
                                    color = mc.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                MiuixSwitch(checked = subs, onCheckedChange = onSubsChange)
                            }
                            MiuixDivider()
                            MiuixArrowPreference(
                                title = t("Load subtitle file"),
                                summary = t("SRT, VTT, ASS, or TTML from your device"),
                                startAction = { MiuixFilledBadge("upload_file", mc.primary, 34) },
                                onClick = onPickSubFile,
                            )
                        }

                        val textTr = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                        if (textTr.isNotEmpty()) {
                            MiuixPanelSection("subtitles", t("Subtitle tracks"))
                            MiuixCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                            ) {
                                textTr.forEachIndexed { i, g ->
                                    if (i > 0) MiuixDivider()
                                    MiuixRadioPreference(
                                        title = trackLabel(g.getTrackFormat(0), i, t("Subtitle")),
                                        selected = g.isSelected,
                                        startAction = { MiuixFilledBadge("closed_caption", mc.primary, 32) },
                                        onClick = { onPickTrack(g) },
                                    )
                                }
                            }
                        }

                        if (assMode) {
                            MiuixCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon("info", null, Modifier.size(18.dp), tint = mc.primary, fill = true)
                                    MiuixText(
                                        text = t("Styled by the .ass file: its own colors, size and position"),
                                        color = mc.onSurfaceVariantSummary,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        } else {
                            MiuixPanelSection("format_size", t("Text size"))
                            MiuixChipGrid(listOf(t("Small"), t("Medium"), t("Large"), "XL"), subSize, 4, onSubSize)
                            MiuixPanelSection("palette", t("Background"))
                            MiuixChipGrid(listOf(t("None"), t("Soft"), t("Solid")), subBg, 3, onSubBg)
                        }

                        if (subUri != null) {
                            MiuixPanelActionButton("delete", t("Remove subtitles"), primary = false, onClick = onRemoveSub)
                        }
                    }

                    "audio" -> {
                        val maxVol = remember(am) { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
                        var vol by remember { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol) }
                        MiuixCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    MiuixRoundControl(
                                        icon = if (muted || vol <= 0f) "volume_off" else "volume_up",
                                        desc = t("Mute"),
                                        size = 46.dp,
                                        bg = if (muted) mc.primary else mc.surfaceContainerHigh,
                                        tint = if (muted) mc.onPrimary else mc.onSurface,
                                        onClick = { onMutedChange(!muted) },
                                    )
                                    Column {
                                        MiuixText(
                                            text = "${(vol * 100).roundToInt()}%",
                                            color = mc.onSurface,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        MiuixText(
                                            text = if (muted) t("Muted") else t("Volume"),
                                            color = mc.onSurfaceVariantSummary,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                                MiuixSlider(
                                    value = vol,
                                    onValueChange = {
                                        vol = it
                                        am.setStreamVolume(AudioManager.STREAM_MUSIC, (it * maxVol).roundToInt(), 0)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        MiuixPanelSection("equalizer", t("Volume boost"))
                        MiuixChipGrid(listOf(t("Off"), "+3 dB", "+6 dB", "+9 dB"), boost, 4, onBoostChange)

                        val aTr = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                        if (aTr.size > 1) {
                            MiuixPanelSection("graphic_eq", t("Audio tracks"))
                            MiuixCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                            ) {
                                aTr.forEachIndexed { i, g ->
                                    if (i > 0) MiuixDivider()
                                    MiuixRadioPreference(
                                        title = trackLabel(g.getTrackFormat(0), i, t("Track")),
                                        selected = g.isSelected,
                                        startAction = { MiuixFilledBadge("music_note", mc.primary, 32) },
                                        onClick = { onPickTrack(g) },
                                    )
                                }
                            }
                        }

                        MiuixCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                        ) {
                            MiuixArrowPreference(
                                title = t("Audio output"),
                                summary = t("Choose where sound plays"),
                                startAction = { MiuixFilledBadge("headphones", mc.primary, 34) },
                                onClick = onOpenAudioOutput,
                            )
                        }
                    }

                    "ratio" -> {
                        MiuixPanelSection("aspect_ratio", t("Scaling"))
                        MiuixChipGrid(FITS, fit, 4, onApplyFit)
                        MiuixPanelSection("crop", t("Aspect ratio"))
                        MiuixChipGrid(
                            options = RATIOS.map { it.second },
                            selected = RATIOS.indexOfFirst { abs(it.first - ratio) < 0.01f },
                            columns = 3,
                        ) { onRatioChange(RATIOS[it].first) }
                        MiuixCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon("info", null, Modifier.size(18.dp), tint = mc.primary, fill = true)
                                MiuixText(
                                    text = t("A chosen aspect ratio crops the picture to that frame. Pick Auto to use the video's own shape."),
                                    color = mc.onSurfaceVariantSummary,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }

                    else -> {
                        MiuixPanelSection("timer", t("Pause playback after"))
                        val mins = listOf(0, 15, 30, 45, 60, 90)
                        MiuixChipGrid(
                            options = mins.map { if (it == 0) t("Off") else t("{0} min", it) },
                            selected = if (sleepEnd == 0L) 0 else -1,
                            columns = 3,
                        ) {
                            onSleepEnd(if (mins[it] == 0) 0L else SystemClock.elapsedRealtime() + mins[it] * 60000L)
                        }
                        if (sleepEnd > 0L) {
                            val rem = ((sleepEnd - nowMs) / 60000 + 1).coerceAtLeast(1)
                            MiuixCard(
                                modifier = Modifier.fillMaxWidth(),
                                colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MiuixFilledBadge("timer", mc.primary, 32)
                                    MiuixText(
                                        text = t("Pausing in {0} min", rem),
                                        color = mc.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixQueuePanel(
    queue: List<Video>,
    video: Video,
    prefs: Prefs,
    shuffle: Boolean,
    autoNext: Boolean,
    modifier: Modifier,
    onShuffle: () -> Unit,
    onAuto: () -> Unit,
    onPick: (Video) -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val idx = queue.indexOfFirst { it.id == video.id }
    val upcoming = if (idx >= 0) queue.drop(idx + 1) else queue
    val earlier = if (idx > 0) queue.take(idx) else emptyList()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiuixToggleChip("shuffle", t("Shuffle"), shuffle, Modifier.weight(1f), onShuffle)
            MiuixToggleChip("skip_next", t("Autoplay"), autoNext, Modifier.weight(1f), onAuto)
        }
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (idx >= 0) item(key = "hero") {
                val th = rememberThumb(video)
                val pr = prefs.progress[video.uri.toString()]
                val f = if (pr != null && pr.dur > 0) (pr.pos.toFloat() / pr.dur).coerceIn(0f, 1f) else 0f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(mc.surfaceContainerHigh)
                        .clickable { onPick(video) },
                ) {
                    if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon("movie", null, Modifier.align(Alignment.Center).size(38.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)), startY = 100f)))
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(mc.primary)
                            .padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon("play_arrow", null, Modifier.size(14.dp), tint = mc.onPrimary, fill = true)
                        MiuixText(t("Now playing"), color = mc.onPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        MiuixText(video.name, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        MiuixText(t("{0} of {1} · {2}", idx + 1, queue.size, fmt(video.dur)), color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                    }
                    if (f > 0.01f) {
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.White.copy(alpha = 0.25f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(mc.primary))
                        }
                    }
                }
            }

            item(key = "h_up") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MiuixText(t("Up next"), color = mc.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    if (upcoming.isNotEmpty()) {
                        MiuixText(
                            text = "${upcoming.size}",
                            color = mc.onPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(mc.primary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (upcoming.isNotEmpty()) {
                        MiuixText(t("{0} left", fmt(upcoming.sumOf { it.dur })), color = mc.onSurfaceVariantSummary, fontSize = 12.sp)
                    }
                }
            }

            if (upcoming.isEmpty()) item(key = "end") {
                MiuixCard(
                    modifier = Modifier.fillMaxWidth(),
                    colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
                ) {
                    MiuixText(
                        text = t("This is the last video in the queue"),
                        color = mc.onSurfaceVariantSummary,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
                }
            }

            itemsIndexed(upcoming, key = { _, q -> "u${q.id}" }) { i, q ->
                MiuixQueueRow(q, idx + 2 + i, i == 0, prefs, false, onPick)
            }

            if (earlier.isNotEmpty()) {
                item(key = "h_prev") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiuixText(t("Played"), color = mc.onSurfaceVariantSummary, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        MiuixText("${earlier.size}", color = mc.onSurfaceVariantSummary, fontSize = 12.sp)
                    }
                }
                itemsIndexed(earlier, key = { _, q -> "e${q.id}" }) { i, q ->
                    MiuixQueueRow(q, i + 1, false, prefs, true, onPick)
                }
            }
        }
    }
}

@Composable
private fun MiuixQueueRow(q: Video, n: Int, next: Boolean, prefs: Prefs, dim: Boolean, onPick: (Video) -> Unit) {
    val mc = MiuixTheme.colorScheme
    val th = rememberThumb(q)
    val pr = prefs.progress[q.uri.toString()]
    val f = if (pr != null && pr.dur > 0) (pr.pos.toFloat() / pr.dur).coerceIn(0f, 1f) else 0f
    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = if (dim) 0.58f else 1f },
        cornerRadius = 16.dp,
        colors = MiuixCardDefaults.defaultColors(
            color = if (next) mc.primary.copy(alpha = 0.14f) else mc.surfaceContainer,
        ),
        onClick = { onPick(q) },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiuixText(
                text = "$n",
                color = if (next) mc.primary else mc.onSurfaceVariantSummary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(18.dp),
            )
            Box(
                modifier = Modifier
                    .size(width = 88.dp, height = 50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(mc.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon("movie", null, Modifier.size(20.dp), tint = mc.onSurfaceVariantSummary, fill = true)
                MiuixText(
                    text = fmt(q.dur),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
                if (f > 0.01f) {
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.4f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(mc.primary))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MiuixText(q.name, color = mc.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (next) {
                        MiuixText(
                            text = "NEXT",
                            color = mc.onPrimary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(mc.primary)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    MiuixText(fmtSize(q.size), color = mc.onSurfaceVariantSummary, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun MiuixAudioOutputDialog(am: AudioManager, player: ExoPlayer, onLost: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val mc = MiuixTheme.colorScheme
    var devices by remember { mutableStateOf(listOutputs(am)) }
    var chosen by remember { mutableIntStateOf(-1) }
    val lostPolicy by rememberUpdatedState(onLost)

    fun route(d: AudioDeviceInfo?) {
        player.setPreferredAudioDevice(if (d != null && !isBt(d)) d else null)
        player.seekTo(player.currentPosition)
    }

    DisposableEffect(am) {
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                devices = listOutputs(am)
            }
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

    val active = devices.firstOrNull { it.id == chosen }
        ?: devices.firstOrNull { isBt(it) }
        ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
        ?: devices.firstOrNull()

    MiuixWindowDialog(
        show = true,
        title = t("Audio output"),
        summary = if (chosen == -1) t("Automatic") else t("Fixed to one device"),
        onDismissRequest = onClose,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                colors = MiuixCardDefaults.defaultColors(color = mc.primary.copy(alpha = 0.14f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MiuixFilledBadge(audioIcon(active), mc.primary, 42)
                    Column(Modifier.weight(1f)) {
                        MiuixText("PLAYING ON", color = mc.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        MiuixText(
                            text = active?.let { deviceLabel(it) } ?: t("Phone speaker"),
                            color = mc.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
            ) {
                MiuixRadioPreference(
                    title = t("Automatic"),
                    summary = t("Let Android choose the best output"),
                    selected = chosen == -1,
                    startAction = { MiuixFilledBadge("tune", mc.primary, 32) },
                    onClick = { chosen = -1; route(null) },
                )
                devices.forEach { d ->
                    MiuixDivider()
                    MiuixRadioPreference(
                        title = deviceLabel(d),
                        summary = audioKind(d),
                        selected = chosen == d.id,
                        startAction = { MiuixFilledBadge(audioIcon(d), mc.primary, 32) },
                        onClick = { chosen = d.id; route(d) },
                    )
                }
            }

            MiuixCard(
                modifier = Modifier.fillMaxWidth(),
                colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainer),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon("info", null, Modifier.size(18.dp), tint = mc.primary, fill = true)
                    MiuixText(
                        text = if (lostPolicy == 1) {
                            t("If a device disconnects, the video will keep playing. Change this in Settings → Playback.")
                        } else {
                            t("If a device disconnects, the video will pause. Change this in Settings → Playback.")
                        },
                        color = mc.onSurfaceVariantSummary,
                        fontSize = 12.sp,
                    )
                }
            }

            MiuixButton(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                colors = MiuixButtonDefaults.buttonColorsPrimary(),
            ) {
                MiuixText(t("Done"), color = mc.onPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun MiuixUpNext(v: Video, total: Int, onPlay: () -> Unit, onCancel: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    val p = remember { Animatable(0f) }
    val playNow by rememberUpdatedState(onPlay)
    LaunchedEffect(v.id) {
        p.animateTo(1f, tween(total * 1000, easing = LinearEasing))
        playNow()
    }
    val secs = ceil((1f - p.value) * total).toInt().coerceIn(1, total)
    val th = rememberThumb(v)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF208080A))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        val wide = maxWidth > maxHeight
        val align = if (wide) TextAlign.Start else TextAlign.Center
        val thumb: @Composable (Modifier) -> Unit = { m ->
            Box(m.clip(RoundedCornerShape(24.dp)).background(Color(0xFF1A1A20))) {
                if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Color(0x78000000)))
                Box(Modifier.align(Alignment.Center).size(if (wide) 92.dp else 112.dp), contentAlignment = Alignment.Center) {
                    MiuixCircularProgress(
                        progress = (1f - p.value).coerceIn(0f, 1f),
                        size = if (wide) 92.dp else 112.dp,
                        strokeWidth = 7.dp,
                        colors = MiuixProgressDefaults.progressIndicatorColors(
                            foregroundColor = mc.primary,
                            backgroundColor = Color(0x40FFFFFF),
                        ),
                    )
                    MiuixText(
                        text = "$secs",
                        fontSize = if (wide) 34.sp else 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }
        val info: @Composable () -> Unit = {
            MiuixText(
                text = t("Up next").uppercase(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = mc.primary,
                textAlign = align,
            )
            MiuixText(
                text = v.name,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                textAlign = align,
            )
            MiuixText(
                text = t("Playing in {0}s", secs),
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.72f),
                textAlign = align,
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiuixTextButton(
                    text = t("Cancel"),
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).testTag("upnext_cancel_button"),
                )
                MiuixButton(
                    onClick = onPlay,
                    colors = MiuixButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f).testTag("upnext_play_button"),
                ) {
                    Icon("play_arrow", null, Modifier.size(18.dp), tint = mc.onPrimary, fill = true)
                    Spacer(Modifier.width(6.dp))
                    MiuixText(t("Play now"), color = mc.onPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (wide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                thumb(Modifier.weight(1.1f).aspectRatio(16f / 9f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.Start) { info() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                thumb(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                Spacer(Modifier.height(4.dp))
                info()
            }
        }
    }
}

@Composable
private fun MiuixRoundControl(
    icon: String,
    desc: String,
    size: Dp,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    bg: Color = Color.Transparent,
    border: Color = Color.Transparent,
    tint: Color = MiuixTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .tvFocusRing(CircleShape, focusedWidth = 2.5.dp)
            .clip(CircleShape)
            .background(bg)
            .then(if (border.alpha > 0f) Modifier.border(0.75.dp, border, CircleShape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            name = icon,
            contentDescription = desc,
            modifier = Modifier.size(size * 0.52f),
            tint = tint.copy(alpha = if (enabled) 1f else 0.35f),
            fill = true,
        )
    }
}

@Composable
private fun MiuixToolButton(
    icon: String,
    desc: String,
    active: Boolean,
    badge: String? = null,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val bg by animateColorAsState(if (active) mc.primary else Color.Transparent, label = "miuixToolBg")
    val tint by animateColorAsState(if (active) mc.onPrimary else mc.onSurface, label = "miuixToolTint")
    Box(
        modifier = Modifier
            .size(38.dp)
            .tvFocusRing(RoundedCornerShape(13.dp), focusedWidth = 2.5.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, desc, Modifier.size(20.dp), tint = tint, fill = true)
        if (badge != null) {
            MiuixText(
                text = badge,
                color = tint,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp, bottom = 1.dp),
            )
        }
    }
}

@Composable
private fun MiuixPanelSection(icon: String, text: String) {
    val mc = MiuixTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 2.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = mc.primary, fill = true)
        MiuixText(
            text = text.uppercase(),
            color = mc.onSurfaceVariantSummary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp,
        )
    }
}

@Composable
private fun MiuixChipGrid(options: List<String>, selected: Int, columns: Int = 4, onSelect: (Int) -> Unit) {
    val mc = MiuixTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.withIndex().chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (i, label) ->
                    val on = i == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) mc.primary else mc.surfaceContainer)
                            .clickable { onSelect(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        MiuixText(
                            text = label,
                            color = if (on) mc.onPrimary else mc.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MiuixPanelActionButton(icon: String, text: String, primary: Boolean, onClick: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    MiuixButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = if (primary) MiuixButtonDefaults.buttonColorsPrimary() else MiuixButtonDefaults.buttonColors(),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (primary) mc.onPrimary else mc.onSurface, fill = true)
        Spacer(Modifier.width(8.dp))
        MiuixText(text, color = if (primary) mc.onPrimary else mc.onSurface, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MiuixToggleChip(icon: String, text: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (on) mc.primary else mc.surfaceContainer)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = if (on) mc.onPrimary else mc.onSurface, fill = true)
        MiuixText(
            text = text,
            color = if (on) mc.onPrimary else mc.onSurface,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}
