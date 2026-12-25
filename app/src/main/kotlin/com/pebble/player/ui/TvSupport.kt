package com.pebble.player.ui

import android.app.ActivityManager
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pebble.player.data.Prefs

/** Effective TV Mode state provided at the root of the Compose hierarchy. */
val LocalTvMode = staticCompositionLocalOf { false }

/** Effective Low-RAM optimization state (auto-enabled on <= ~1.5 GB RAM or system low-RAM flag). */
val LocalLowRam = staticCompositionLocalOf { false }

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
    0 -> 190.dp
    2 -> 276.dp
    else -> 228.dp
}

/** Adds safe overscan margin when running in TV mode so UI never clips on older TVs. */
@Composable
fun Modifier.tvOverscanSafe(horizontal: Dp = 20.dp, vertical: Dp = 10.dp): Modifier =
    if (LocalTvMode.current) this.padding(horizontal = horizontal, vertical = vertical) else this

/**
 * Draws a crisp D-pad / remote focus ring when focused.
 * On low-RAM devices, scaling animation is disabled to avoid extra GPU layer allocations.
 * On touch phones with no focus, this draws nothing.
 */
fun Modifier.tvFocusRing(
    shape: Shape = RoundedCornerShape(24.dp),
    focusedColor: Color = Color.Unspecified,
    focusedWidth: Dp = 3.dp,
    scaleOnFocus: Float = 1.03f,
): Modifier = composed {
    val tv = LocalTvMode.current
    val lowRam = LocalLowRam.current
    val primary = if (focusedColor == Color.Unspecified) MaterialTheme.colorScheme.primary else focusedColor
    var focused by remember { mutableStateOf(false) }
    val ringColor by animateColorAsState(
        targetValue = if (focused) primary else Color.Transparent,
        animationSpec = tween(if (lowRam) 0 else 150),
        label = "tvRingColor",
    )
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
        .then(if (ringColor.alpha > 0f) Modifier.border(focusedWidth, ringColor, shape) else Modifier)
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
            panel = Color(0xFF060606),
            card = Color(0xFF101010),
            cardBorder = Color.White.copy(alpha = 0.12f),
            text = Color.White,
            textMuted = Color.White.copy(alpha = 0.66f),
            chipBg = Color.White.copy(alpha = 0.10f),
            focusBg = Color.White,
            focusFg = Color(0xFF0E0B18),
            focusBorder = Color.White,
        )
        else -> TvPalette(
            isLight = false,
            isAmoled = false,
            bg = Color(0xFF0A0812),
            panel = Color(0xFF13101F),
            card = Color.White.copy(alpha = 0.06f),
            cardBorder = Color.White.copy(alpha = 0.09f),
            text = Color.White,
            textMuted = Color.White.copy(alpha = 0.65f),
            chipBg = Color.White.copy(alpha = 0.10f),
            focusBg = Color.White,
            focusFg = Color(0xFF0E0B18),
            focusBorder = Color.White,
        )
    }
}

