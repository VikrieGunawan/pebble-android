package com.pebble.player.ui

import android.os.Build
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaLibraryInfo
import androidx.media3.common.PlaybackException
import com.pebble.player.data.Video

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay

/** The website's "An Error has Occurred" screen, filled with the real error Media3 reports. */
@Composable
fun PlayerErrorScreen(e: PlaybackException, v: Video, onRetry: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val isTv = LocalTvMode.current
    val appVer = remember { currentVersion(ctx) }
    val cause = e.cause?.let { "${it.javaClass.simpleName}: ${it.message ?: "-"}" } ?: "-"
    val details = listOf(
        t("Video") to v.name, t("Format") to v.ext.ifEmpty { "-" }, t("Size") to fmtSize(v.size), t("Folder") to v.path.ifEmpty { v.folder },
        t("Error") to e.errorCodeName, t("Code") to e.errorCode.toString(), t("Cause") to cause,
        "Android" to t("{0} (API {1})", Build.VERSION.RELEASE, Build.VERSION.SDK_INT), t("Device") to "${Build.MANUFACTURER} ${Build.MODEL}",
        t("Player") to "Media3 ${MediaLibraryInfo.VERSION}", t("App") to appVer,
    )
    if (isTv) {
        TvPlayerErrorScreen(
            video = v,
            errorName = e.errorCodeName,
            code = e.errorCode.toString(),
            message = e.message,
            details = details,
            onRetry = onRetry,
            onClose = onClose,
        )
    } else {
        ErrorPage(e.errorCodeName, e.errorCode.toString(), e.message, details, onRetry, onClose)
    }
}

/** Remote-friendly Leanback two-pane video playback error screen for Android TV. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvPlayerErrorScreen(
    video: Video,
    errorName: String,
    code: String,
    message: String?,
    details: List<Pair<String, String>>,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val errRed = Color(0xFFFF5C5C)
    val retryReq = remember { FocusRequester() }
    val detailFirstReq = remember { FocusRequester() }
    val density = LocalDensity.current
    val detailBringSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(marginPx = with(density) { 24.dp.toPx() }, centerPivot = true)
    }

    LaunchedEffect(Unit) {
        delay(60)
        runCatching { retryReq.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(tvP.bg)
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        // Subtle cinema red glow behind the left error summary
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0f to errRed.copy(alpha = 0.22f),
                        0.55f to errRed.copy(alpha = 0.05f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 44.dp, vertical = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left pane: Icon badge, headline, failed video card, error pill, and TV action pills
            Column(
                Modifier
                    .weight(0.46f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(errRed.copy(alpha = 0.20f))
                        .border(1.5.dp, errRed.copy(alpha = 0.45f), RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon("error", null, Modifier.size(38.dp), tint = errRed)
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    t("An Error has Occurred"),
                    color = tvP.text,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(errRed.copy(alpha = 0.18f))
                            .border(1.dp, errRed.copy(alpha = 0.42f), RoundedCornerShape(50))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            "$errorName · $code",
                            color = errRed,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!message.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        t(message),
                        color = tvP.textMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(18.dp))
                // Compact failed video summary card
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(tvP.card)
                        .border(1.dp, tvP.cardBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon("movie", null, Modifier.size(22.dp), tint = accent)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            video.name,
                            color = tvP.text,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOfNotNull(
                            video.ext.takeIf { it.isNotBlank() }?.uppercase(),
                            video.res.takeIf { it.isNotBlank() && it != video.ext },
                            if (video.size > 0L) fmtSize(video.size) else null,
                        ).joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Text(
                                meta,
                                color = tvP.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvActionPill(
                        text = t("Try again"),
                        icon = "refresh",
                        primary = true,
                        height = 50.dp,
                        autoScroll = false,
                        modifier = Modifier
                            .focusRequester(retryReq)
                            .focusProperties { right = detailFirstReq },
                        onClick = onRetry,
                    )
                    TvActionPill(
                        text = t("Go back"),
                        icon = "arrow_back",
                        height = 50.dp,
                        autoScroll = false,
                        modifier = Modifier.focusProperties { right = detailFirstReq },
                        onClick = onClose,
                    )
                }
            }

            // Right pane: Solid rounded card with D-pad scrollable technical details
            Column(
                Modifier
                    .weight(0.54f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(28.dp))
                    .background(tvP.panel)
                    .border(1.dp, tvP.cardBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 24.dp, vertical = 22.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon("info", null, Modifier.size(20.dp), tint = accent)
                    Text(
                        t("Details"),
                        color = tvP.text,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(14.dp))
                val scroll = rememberScrollState()
                CompositionLocalProvider(LocalBringIntoViewSpec provides detailBringSpec) {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(scroll),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        details.forEachIndexed { idx, (label, value) ->
                            var rowFocused by remember { mutableStateOf(false) }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .then(if (idx == 0) Modifier.focusRequester(detailFirstReq) else Modifier)
                                    .focusProperties { left = retryReq }
                                    .onFocusChanged { rowFocused = it.isFocused || it.hasFocus }
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (rowFocused) accent.copy(alpha = 0.16f) else tvP.card)
                                    .tvFocusHalo(
                                        focused = rowFocused,
                                        shape = RoundedCornerShape(14.dp),
                                        accent = accent,
                                        idleBorder = Color.Transparent,
                                        borderWidth = 2.dp,
                                    )
                                    .focusable()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Text(
                                    label,
                                    Modifier.width(104.dp),
                                    color = if (rowFocused) accent else tvP.textMuted,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    value,
                                    Modifier.weight(1f),
                                    color = tvP.text,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    lineHeight = 18.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Same screen for any source (local file, YouTube...). */
@Composable
fun ErrorPage(name: String, code: String, message: String?, details: List<Pair<String, String>>, onRetry: () -> Unit, onClose: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val dim = Color(0xB3FFFFFF)

    val head: @Composable () -> Unit = {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(Color(0x33FF6B6B)), contentAlignment = Alignment.Center) {
                Icon("error", null, Modifier.size(38.dp), tint = Color(0xFFFF6B6B))
            }
            Spacer(Modifier.height(4.dp))
            Text(t("An Error has Occurred"), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text(name, color = cs.primary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(t("Error code:") + " $code", color = dim, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            if (!message.isNullOrBlank()) Text(t(message), color = dim, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.height(46.dp).clip(RoundedCornerShape(16.dp)).background(cs.primary).clickable(onClick = onRetry).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) { Icon("refresh", null, Modifier.size(20.dp), tint = cs.onPrimary); Text(t("Try again"), color = cs.onPrimary, fontWeight = FontWeight.ExtraBold) }
                Row(
                    Modifier.height(46.dp).clip(RoundedCornerShape(16.dp)).background(Color(0x26FFFFFF)).clickable(onClick = onClose).padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) { Icon("arrow_back", null, Modifier.size(20.dp), tint = Color.White); Text(t("Go back"), color = Color.White, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
    val info: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(t("Details").uppercase(), color = dim, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
            details.forEach { (k, value) ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(k, Modifier.width(96.dp), color = dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    Text(value, Modifier.weight(1f), color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF0B0814)).pointerInput(Unit) { detectTapGestures { } }) {
        if (maxWidth > maxHeight) Row(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 32.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) { head() }
            Box(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()), contentAlignment = Alignment.CenterStart) { info() }
        } else Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(24.dp),
        ) { head(); info() }
    }
}
