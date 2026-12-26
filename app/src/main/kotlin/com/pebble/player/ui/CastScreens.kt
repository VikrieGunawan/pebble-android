package com.pebble.player.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebble.player.cast.CastPayload
import com.pebble.player.cast.PhoneCastSender
import com.pebble.player.cast.TvCastReceiver
import com.pebble.player.data.Video

/**
 * Android TV Cast Receiver screen placed between History and Settings in the TV Sidebar.
 * Shows live TV receiver status, local Wi-Fi / Hotspot IP address, connection tips,
 * and quick replay for the last video streamed from a phone.
 */
@Composable
fun TvCastScreen(
    receiver: TvCastReceiver,
    topFocusReq: FocusRequester = remember { FocusRequester() },
    onPlayLast: (CastPayload) -> Unit,
) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val running by receiver.running.collectAsState()
    val port by receiver.port.collectAsState()
    val ips by receiver.localIps.collectAsState()
    val last by receiver.lastReceived.collectAsState()
    val density = LocalDensity.current
    val bringSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(marginPx = with(density) { 24.dp.toPx() }, centerPivot = true)
    }

    LaunchedEffect(Unit) {
        receiver.refreshIps()
    }

    val okGreen = Color(0xFF39D98A)
    val statusColor = if (running) okGreen else tvP.textMuted

    Column(Modifier.fillMaxSize()) {
        // Header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp)
                .padding(top = 28.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon("devices", null, Modifier.size(26.dp), tint = accent)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    t("Cast to TV"),
                    color = tvP.text,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    t("Stream videos from your phone over Wi-Fi or Hotspot"),
                    color = tvP.textMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(statusColor.copy(alpha = 0.16f))
                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor))
                    Text(
                        if (running) t("Ready to receive") else t("Receiver stopped"),
                        color = statusColor,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        CompositionLocalProvider(LocalBringIntoViewSpec provides bringSpec) {
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Left column: TV connection address & controls
                Column(
                    Modifier
                        .weight(1.05f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(tvP.panel)
                            .border(1.dp, tvP.cardBorder, RoundedCornerShape(24.dp))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon("tv", null, Modifier.size(22.dp), tint = accent)
                            Text(
                                receiver.deviceName,
                                color = tvP.text,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            t("TV address"),
                            color = tvP.textMuted,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (ips.isEmpty()) {
                            Text(
                                t("No Wi-Fi or Hotspot connection detected"),
                                color = Color(0xFFFF8B5C),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ips.forEach { ip ->
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(tvP.card)
                                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                    ) {
                                        Text(
                                            "$ip:$port",
                                            color = tvP.text,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TvActionPill(
                                text = if (running) t("Stop receiver") else t("Start receiver"),
                                icon = if (running) "close" else "play_arrow",
                                primary = !running,
                                height = 46.dp,
                                autoScroll = false,
                                modifier = Modifier.focusRequester(topFocusReq),
                                onClick = { if (running) receiver.stop() else receiver.start() },
                            )
                            TvActionPill(
                                text = t("Refresh IP"),
                                icon = "refresh",
                                height = 46.dp,
                                autoScroll = false,
                                onClick = { receiver.refreshIps() },
                            )
                        }
                    }

                    // Last received video quick replay card
                    last?.let { payload ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(tvP.panel)
                                .border(1.dp, tvP.cardBorder, RoundedCornerShape(24.dp))
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                t("Last received video"),
                                color = tvP.textMuted,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                payload.title,
                                color = tvP.text,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta = listOfNotNull(
                                payload.ext.takeIf { it.isNotBlank() }?.uppercase(),
                                if (payload.w > 0 && payload.h > 0) "${minOf(payload.w, payload.h)}p" else null,
                                if (payload.dur > 0L) fmt(payload.dur) else null,
                                if (payload.size > 0L) fmtSize(payload.size) else null,
                            ).joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(meta, color = tvP.textMuted, style = MaterialTheme.typography.bodySmall)
                            }
                            TvActionPill(
                                text = t("Play again"),
                                icon = "play_arrow",
                                primary = true,
                                height = 44.dp,
                                autoScroll = false,
                                onClick = { onPlayLast(payload) },
                            )
                        }
                    }
                }

                // Right column: Clear step-by-step instructions
                Column(
                    Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(tvP.panel)
                        .border(1.dp, tvP.cardBorder, RoundedCornerShape(24.dp))
                        .padding(22.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        t("How to connect"),
                        color = tvP.text,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    TvCastStep(
                        num = "1",
                        icon = "link",
                        title = t("Same Wi-Fi or Hotspot"),
                        body = t("Connect both your phone and TV to the same Wi-Fi, or turn on your phone Hotspot and connect the TV to it."),
                    )
                    TvCastStep(
                        num = "2",
                        icon = "smartphone",
                        title = t("Open Cast on your phone"),
                        body = t("Open Pebble Player on your phone, open the Cast tab, and pick this TV or enter the IP address shown on the left."),
                    )
                    TvCastStep(
                        num = "3",
                        icon = "closed_caption",
                        title = t("Original quality & subtitles"),
                        body = t("Direct local streaming keeps the exact video title, embedded subtitles, and default player controls with no internet needed."),
                    )
                }
            }
        }
    }
}

@Composable
private fun TvCastStep(num: String, icon: String, title: String, body: String) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tvP.card)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(num, color = accent, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, null, Modifier.size(16.dp), tint = accent)
                Text(title, color = tvP.text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(body, color = tvP.textMuted, style = MaterialTheme.typography.bodySmall, lineHeight = 18.sp)
        }
    }
}

/**
 * Phone / Tablet Cast Sender screen.
 * Discovers TVs on the same Wi-Fi or Hotspot (plus manual IP fallback) and streams
 * any local video directly over HTTP Range requests with embedded subtitles intact.
 */
@Composable
fun MobileCastScreen(
    sender: PhoneCastSender,
    videos: List<Video>,
) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val devices by sender.devices.collectAsState()
    val scanning by sender.scanning.collectAsState()
    val selected by sender.selectedDevice.collectAsState()
    val activeVideo by sender.activeVideo.collectAsState()
    val sending by sender.sending.collectAsState()
    val localIps by sender.localIps.collectAsState()
    val statusMsg by sender.statusMsg.collectAsState()
    val errorMsg by sender.errorMsg.collectAsState()

    var manualIp by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        sender.refreshIps()
        if (devices.isEmpty()) sender.scan()
    }

    LaunchedEffect(statusMsg) {
        if (statusMsg == "cast_sent") {
            pebbleToast(ctx, t("Streaming to TV"))
            sender.clearMessages()
        }
    }
    LaunchedEffect(errorMsg) {
        val msg = when (errorMsg) {
            "ip_invalid" -> t("Enter a valid TV IP address")
            "tv_unreachable" -> t("Couldn't reach TV at that address")
            "no_tv_selected" -> t("Select a TV first")
            "no_local_network" -> t("Connect to Wi-Fi or turn on Hotspot first")
            "cast_failed" -> t("Failed to send video to TV")
            else -> null
        }
        if (msg != null) {
            pebbleToast(ctx, msg)
            sender.clearMessages()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            // Header card with connection info & Scan action
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cs.surfaceContainer)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon("devices", null, Modifier.size(24.dp), tint = cs.primary)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(t("Cast to TV"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        val sub = localIps.firstOrNull()?.let { "${t("This phone")}: $it" }
                            ?: t("No Wi-Fi or Hotspot connection detected")
                        Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(cs.primary)
                            .clickable(enabled = !scanning) { sender.scan() }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (scanning) {
                                CircularProgressIndicator(Modifier.size(16.dp), color = cs.onPrimary, strokeWidth = 2.dp)
                            } else {
                                Icon("sync", null, Modifier.size(18.dp), tint = cs.onPrimary)
                            }
                            Text(t("Scan"), color = cs.onPrimary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(
                    t("Connect both devices to the same Wi-Fi or phone Hotspot. Embedded subtitles stay intact."),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
        }

        // Manual TV IP connect row
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cs.surfaceContainer)
                    .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon("link", null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (manualIp.isEmpty()) {
                        Text(t("Enter TV IP (e.g. 192.168.1.25)"), color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BasicTextField(
                        value = manualIp,
                        onValueChange = { manualIp = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(cs.primary),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { if (manualIp.isNotBlank()) sender.pingAndAdd(manualIp) }),
                    )
                }
                Box(
                    Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cs.primaryContainer)
                        .clickable(enabled = !scanning && manualIp.isNotBlank()) { sender.pingAndAdd(manualIp) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(t("Connect"), color = cs.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Discovered TVs list
        item {
            Text(
                t("Available TVs"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }
        if (devices.isEmpty()) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cs.surfaceContainerLow)
                        .padding(16.dp),
                ) {
                    Text(
                        if (scanning) t("Searching for Pebble TV...") else t("No TVs found yet. Open Cast to TV on your TV and tap Scan."),
                        color = cs.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        } else {
            items(devices, key = { it.id }) { dev ->
                val isSel = selected?.id == dev.id
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSel) cs.primaryContainer else cs.surfaceContainer)
                        .border(if (isSel) 1.5.dp else 0.dp, if (isSel) cs.primary else Color.Transparent, RoundedCornerShape(18.dp))
                        .clickable { sender.selectDevice(dev) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon("tv", null, Modifier.size(24.dp), tint = if (isSel) cs.primary else cs.onSurfaceVariant)
                    Column(Modifier.weight(1f)) {
                        Text(dev.name, color = if (isSel) cs.onPrimaryContainer else cs.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${dev.host}:${dev.port}", color = if (isSel) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                    if (isSel) Icon("check", null, Modifier.size(20.dp), tint = cs.primary)
                }
            }
        }

        // Active stream banner
        activeVideo?.let { av ->
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cs.primary.copy(alpha = 0.14f))
                        .border(1.dp, cs.primary.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon("play_arrow", null, Modifier.size(22.dp), tint = cs.primary)
                    Column(Modifier.weight(1f)) {
                        Text(t("Streaming to TV"), color = cs.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(av.name, color = cs.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(cs.surface)
                            .clickable { sender.stopStream() }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(t("Stop"), color = cs.onSurface, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Videos to stream
        item {
            Text(
                t("Tap a video to play on TV"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = cs.onSurface,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
        }
        items(videos, key = { it.id }) { v ->
            val bmp = rememberThumb(v)
            val isActive = activeVideo?.id == v.id
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isActive) cs.primaryContainer.copy(alpha = 0.7f) else cs.surfaceContainer)
                    .clickable(enabled = !sending) { sender.castVideo(v) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(width = 84.dp, height = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cs.surfaceContainerHighest),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bmp != null) {
                        Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Icon("movie", null, Modifier.size(22.dp), tint = cs.onSurfaceVariant)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(v.name, color = cs.onSurface, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val meta = listOfNotNull(
                        v.res.takeIf { it.isNotBlank() },
                        if (v.dur > 0L) fmt(v.dur) else null,
                        if (v.size > 0L) fmtSize(v.size) else null,
                    ).joinToString(" · ")
                    Text(meta, color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (sending && isActive) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = cs.primary, strokeWidth = 2.dp)
                } else {
                    Icon("play_arrow", t("Play on TV"), Modifier.size(24.dp), tint = cs.primary)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
