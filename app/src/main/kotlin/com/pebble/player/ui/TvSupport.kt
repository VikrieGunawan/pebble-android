package com.pebble.player.ui

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pebble.player.data.Prefs

/** Effective TV Mode state provided at the root of the Compose hierarchy. */
val LocalTvMode = staticCompositionLocalOf { false }

/** Effective Low-RAM optimization state (auto-enabled on <= ~1.5 GB RAM or system low-RAM flag). */
val LocalLowRam = staticCompositionLocalOf { false }

/** Tracks the last focused video card so closing the TV player restores focus cleanly without opening the Sidebar. */
class TvVideoFocusRegistry {
    private val reqs = HashMap<String, FocusRequester>()
    var lastKey: String? = null
    var lastVideoId: Long = -1L

    fun register(key: String, req: FocusRequester) {
        reqs[key] = req
    }

    fun unregister(key: String) {
        reqs.remove(key)
    }

    fun requestRestore(): Boolean {
        val k = lastKey
        if (k != null && reqs[k]?.let { runCatching { it.requestFocus() }.isSuccess } == true) return true
        val vid = lastVideoId
        if (vid >= 0L) {
            val match = reqs.entries.firstOrNull { it.key.startsWith("$vid@") }
            if (match != null && runCatching { match.value.requestFocus() }.isSuccess) return true
        }
        return false
    }
}

val LocalTvVideoFocus = staticCompositionLocalOf<TvVideoFocusRegistry?> { null }

/** Tracks the last focused FocusRequester inside a scrolled TV right pane so Left/Right preserves exact focus & scroll. */
val LocalTvPaneTracker = staticCompositionLocalOf<((FocusRequester) -> Unit)?> { null }

/**
 * Single-pass BringIntoViewSpec with Leanback-style center-pivot scrolling and optional scroll lock.
 * Keeps the focused item near the vertical center (clamped automatically at 0 and maxScroll) while
 * eliminating competing double-scroll jitter.
 */
class EdgeMarginBringIntoViewSpec(
    private val marginPx: Float = 0f,
    private val lockScroll: () -> Boolean = { false },
    private val centerPivot: Boolean = true,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (lockScroll()) return 0f
        if (containerSize <= 0f) return 0f
        if (centerPivot) {
            if (size >= containerSize) return offset - marginPx * 0.25f
            // Default Android TV / Leanback pivot: pull the focused item toward the vertical center.
            // Compose's scroll container clamps automatically at [0, maxScroll].
            return (offset + size * 0.5f) - (containerSize * 0.5f)
        }
        val leading = offset - marginPx
        val trailing = offset + size + marginPx
        return when {
            leading >= 0f && trailing <= containerSize -> 0f
            size + marginPx * 2f > containerSize -> offset - marginPx * 0.25f
            leading < 0f -> leading
            else -> trailing - containerSize
        }
    }
}

/** True when the device is detected as an Android TV / Google TV / Leanback device. */
fun isAndroidTv(context: Context): Boolean {
    val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    if (uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) return true
    val pm = context.packageManager
    return pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
        pm.hasSystemFeature("android.software.leanback_only")
}

/** Total device RAM in megabytes (returns 0 if unavailable). */
fun totalRamMb(context: Context): Int {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return (info.totalMem / (1024L * 1024L)).toInt()
}

/**
 * True on low-RAM Android / TV devices (system low-RAM flag or <= 1.5 GB total RAM,
 * which reliably catches all 1 GB RAM Android TV boxes and sticks).
 */
fun isLowRamDevice(context: Context): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    if (am.isLowRamDevice) return true
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    return info.totalMem in 1L..1_610_612_736L
}

/** Resolve user preference (0 auto, 1 on, 2 off) into effective TV mode boolean. */
fun resolveTvMode(context: Context, setting: Int): Boolean = when (setting) {
    1 -> true
    2 -> false
    else -> isAndroidTv(context)
}

/** Resolve user preference (0 auto, 1 on, 2 off) into effective low-RAM optimization boolean. */
fun resolveLowRam(context: Context, setting: Int): Boolean = when (setting) {
    1 -> true
    2 -> false
    else -> isLowRamDevice(context)
}

/** Returns responsive minimum adaptive card width sized for 10-foot TV viewing (720p/1080p/4K). */
fun tvCardMinWidth(prefs: Prefs): Dp = when (prefs.gridSize.coerceIn(0, 2)) {
    0 -> 180.dp
    2 -> 296.dp
    else -> 228.dp
}

/** Returns responsive horizontal carousel video card width for TV Home swimlanes. */
fun tvHomeCardWidth(prefs: Prefs): Dp = when (prefs.gridSize.coerceIn(0, 2)) {
    0 -> 196.dp
    2 -> 328.dp
    else -> 252.dp
}

/** Returns responsive folder tile width for TV Home and Library folder rows. */
fun tvFolderTileWidth(prefs: Prefs): Dp = when (prefs.gridSize.coerceIn(0, 2)) {
    0 -> 180.dp
    2 -> 296.dp
    else -> 228.dp
}

/** Adds safe overscan margin when running in TV mode so UI never clips on older TVs. */
@Composable
fun Modifier.tvOverscanSafe(horizontal: Dp = 20.dp, vertical: Dp = 10.dp): Modifier =
    if (LocalTvMode.current) this.padding(horizontal = horizontal, vertical = vertical) else this

/** Clickable modifier with NO default greyish Material focus/ripple overlay — ideal for custom TV focus styles. */
fun Modifier.tvClickable(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    this.clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

/** Combined clickable (OK + long-press menu) with NO default greyish Material focus/ripple overlay. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tvCombinedClickable(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    this.combinedClickable(
        interactionSource = src,
        indication = null,
        enabled = enabled,
        onLongClick = onLongClick,
        onClick = onClick,
    )
}

/**
 * Draws a modern, vivid double-layered TV focus halo (crisp accent border + soft outer glow)
 * without muddy grey default overlays. Works identically on Light, Dark, AMOLED, and video frames.
 */
fun Modifier.tvFocusHalo(
    focused: Boolean,
    shape: Shape = RoundedCornerShape(20.dp),
    accent: Color = Color.Unspecified,
    idleBorder: Color = Color.Transparent,
    borderWidth: Dp = 2.5.dp,
    idleWidth: Dp = 1.dp,
): Modifier = composed {
    val lowRam = LocalLowRam.current
    val resolvedAccent = if (accent == Color.Unspecified) MaterialTheme.colorScheme.primary else accent
    val strokeColor = if (lowRam) {
        if (focused) resolvedAccent else idleBorder
    } else {
        animateColorAsState(
            targetValue = if (focused) resolvedAccent else idleBorder,
            animationSpec = tween(120),
            label = "tvHaloStroke",
        ).value
    }
    val glowAlpha = if (lowRam) {
        if (focused) 0.36f else 0f
    } else {
        animateFloatAsState(
            targetValue = if (focused) 0.40f else 0f,
            animationSpec = tween(120),
            label = "tvHaloGlow",
        ).value
    }
    this
        .drawWithContent {
            drawContent()
            if (glowAlpha > 0.01f) {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(
                    outline = outline,
                    color = resolvedAccent.copy(alpha = glowAlpha),
                    style = Stroke(width = (borderWidth.toPx() + 4.dp.toPx())),
                )
            }
        }
        .then(
            if (strokeColor.alpha > 0.005f) {
                Modifier.border(if (focused) borderWidth else idleWidth, strokeColor, shape)
            } else Modifier,
        )
}

/**
 * Ensures any focused TV item scrolls smoothly into view with generous vertical & horizontal margin
 * so rows, folders, and About buttons never get clipped or squeezed against viewport edges.
 */
@Composable
internal fun Modifier.tvAutoScroll(focused: Boolean, extraPadDp: Int = 28): Modifier {
    val br = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    var itemSize by remember { mutableStateOf(IntSize.Zero) }
    val padPx = with(density) { extraPadDp.dp.toPx() }
    LaunchedEffect(focused) {
        if (focused) {
            val rect = Rect(
                left = -padPx * 0.4f,
                top = -padPx,
                right = itemSize.width.toFloat().coerceAtLeast(1f) + padPx * 0.4f,
                bottom = itemSize.height.toFloat().coerceAtLeast(1f) + padPx,
            )
            runCatching { br.bringIntoView(rect) }
        }
    }
    return this
        .onSizeChanged { itemSize = it }
        .bringIntoViewRequester(br)
}

/**
 * Draws a crisp D-pad / remote accent focus ring + glow when focused.
 * On low-RAM devices, scaling animation is disabled to avoid extra GPU layer allocations.
 * On touch phones with no focus, this draws nothing.
 */
fun Modifier.tvFocusRing(
    shape: Shape = RoundedCornerShape(24.dp),
    focusedColor: Color = Color.Unspecified,
    focusedWidth: Dp = 2.5.dp,
    scaleOnFocus: Float = 1.03f,
): Modifier = composed {
    val tv = LocalTvMode.current
    val lowRam = LocalLowRam.current
    val primary = if (focusedColor == Color.Unspecified) MaterialTheme.colorScheme.primary else focusedColor
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && tv && !lowRam) scaleOnFocus else 1f,
        animationSpec = if (lowRam) tween(0) else androidx.compose.animation.core.spring(dampingRatio = 0.74f, stiffness = 420f),
        label = "tvRingScale",
    )
    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .graphicsLayer {
            if (sc != 1f) {
                scaleX = sc
                scaleY = sc
            }
        }
        .tvFocusHalo(focused = focused, shape = shape, accent = primary, borderWidth = focusedWidth)
}

/** Reactive TV color palette that follows Light mode, Dark mode, and Pure Black AMOLED mode. */
data class TvPalette(
    val isLight: Boolean,
    val isAmoled: Boolean,
    val bg: Color,
    val panel: Color,
    val card: Color,
    val cardBorder: Color,
    val text: Color,
    val textMuted: Color,
    val chipBg: Color,
    val focusBg: Color,
    val focusFg: Color,
    val focusBorder: Color,
)

@Composable
fun rememberTvPalette(): TvPalette {
    val cs = MaterialTheme.colorScheme
    val isLight = cs.background.red * 0.299f + cs.background.green * 0.587f + cs.background.blue * 0.114f > 0.5f
    val isAmoled = !isLight && cs.background == Color.Black
    return when {
        isLight -> TvPalette(
            isLight = true,
            isAmoled = false,
            bg = cs.background,
            panel = cs.surfaceContainerLowest,
            card = cs.surfaceContainer,
            cardBorder = cs.outlineVariant.copy(alpha = 0.55f),
            text = cs.onBackground,
            textMuted = cs.onSurfaceVariant,
            chipBg = cs.surfaceContainerHighest,
            focusBg = cs.primary,
            focusFg = cs.onPrimary,
            focusBorder = cs.primary,
        )
        isAmoled -> TvPalette(
            isLight = false,
            isAmoled = true,
            bg = Color.Black,
            panel = Color(0xFF070709),
            card = Color(0xFF121216),
            cardBorder = Color.White.copy(alpha = 0.12f),
            text = Color.White,
            textMuted = Color.White.copy(alpha = 0.68f),
            chipBg = Color.White.copy(alpha = 0.11f),
            focusBg = cs.primary,
            focusFg = Color.White,
            focusBorder = cs.primary,
        )
        else -> TvPalette(
            isLight = false,
            isAmoled = false,
            bg = Color(0xFF0A0812),
            panel = Color(0xFF13101F),
            card = Color.White.copy(alpha = 0.065f),
            cardBorder = Color.White.copy(alpha = 0.10f),
            text = Color.White,
            textMuted = Color.White.copy(alpha = 0.66f),
            chipBg = Color.White.copy(alpha = 0.11f),
            focusBg = cs.primary,
            focusFg = Color.White,
            focusBorder = cs.primary,
        )
    }
}


