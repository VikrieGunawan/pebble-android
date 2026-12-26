package com.pebble.player.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pebble.player.data.Prefs
import com.pebble.player.data.Store
import com.pebble.player.data.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Centered widescreen Android TV video context menu (replaces the phone bottom sheet on TV).
 * Fits comfortably on 720p/1080p TV screens with D-pad focus rings and smooth auto-scrolling.
 */
@Composable
fun TvVideoMenuDialog(
    v: Video,
    prefs: Prefs,
    store: Store,
    onPlay: () -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = LocalApp.current
    val bmp = rememberThumb(v)
    val fav = v.uri.toString() in prefs.favs
    val inHistory = v.uri.toString() in prefs.progress
    val coverFile = app.media.coverFile(v.id)
    val coverVer = ThumbCache.ver.intValue
    val hasCover = remember(coverVer) { coverFile.exists() }

    var details by remember { mutableStateOf(false) }
    var confirmDel by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf(v.name) }
    var busy by remember { mutableStateOf<String?>(null) }
    var copyMode by remember { mutableStateOf(true) }
    var afterWrite by remember { mutableStateOf<(() -> Unit)?>(null) }

    val playFocus = remember { FocusRequester() }
    val shareFocus = remember { FocusRequester() }
    val rightScroll = rememberScrollState()
    val rightReqs = remember { List(12) { FocusRequester() } }
    var lastRightIdx by remember { mutableIntStateOf(-1) }
    var lockRightScroll by remember { mutableStateOf(false) }
    var rightItemCount by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current
    val rightSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(
            marginPx = with(density) { 20.dp.toPx() },
            lockScroll = { lockRightScroll },
        )
    }
    LaunchedEffect(lockRightScroll) {
        if (lockRightScroll) {
            delay(180)
            lockRightScroll = false
        }
    }
    fun focusRightPane() {
        val targetIdx = if (lastRightIdx < 0) 0 else lastRightIdx.coerceIn(0, (rightItemCount - 1).coerceAtLeast(0))
        if (rightScroll.value > 0) lockRightScroll = true
        runCatching { rightReqs[targetIdx].requestFocus() }
    }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { playFocus.requestFocus() }
    }

    fun toast(s: String) = pebbleToast(ctx, s)
    fun realName(): String {
        val n = try {
            ctx.contentResolver.query(v.uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (_: Exception) { null }
        return n ?: (v.name + "." + v.ext.lowercase())
    }

    val delLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            onRescan()
            onDismiss()
        }
    }
    val writeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) afterWrite?.invoke()
        afterWrite = null
    }

    fun renameNow(cv: ContentValues) {
        try {
            if (ctx.contentResolver.update(v.uri, cv, null, null) > 0) {
                toast(t("Renamed"))
                onRescan()
                onDismiss()
            } else toast(t("Couldn't rename"))
        } catch (e: SecurityException) {
            try {
                val sender = if (Build.VERSION.SDK_INT >= 30) {
                    MediaStore.createWriteRequest(ctx.contentResolver, listOf(v.uri)).intentSender
                } else {
                    (e as? android.app.RecoverableSecurityException)?.userAction?.actionIntent?.intentSender
                }
                if (sender == null) toast(t("Couldn't rename")) else {
                    afterWrite = { renameNow(cv) }
                    writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
                }
            } catch (_: Exception) { toast(t("Couldn't rename")) }
        } catch (_: Exception) { toast(t("Couldn't rename")) }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { tvSaveCover(ctx, u, coverFile) }
            if (ok) {
                ThumbCache.invalidate(v.id)
                toast(t("Cover image updated"))
            } else toast(t("Couldn't use that image"))
        }
    }
    val destPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) scope.launch {
            val name = realName()
            busy = if (copyMode) t("Copying…") else t("Moving…")
            val ok = withContext(Dispatchers.IO) { tvCopyToTree(ctx, v.uri, tree, name) }
            busy = null
            if (!ok) toast(t("Couldn't copy the video"))
            else if (copyMode) {
                toast(t("Copied"))
                onRescan()
                onDismiss()
            } else if (Build.VERSION.SDK_INT >= 30) {
                toast(t("Copied — confirm to remove the original"))
                try {
                    delLauncher.launch(
                        IntentSenderRequest.Builder(
                            MediaStore.createDeleteRequest(ctx.contentResolver, listOf(v.uri)).intentSender,
                        ).build(),
                    )
                } catch (_: Exception) { toast(t("Copied, but couldn't remove the original")) }
            } else {
                try {
                    ctx.contentResolver.delete(v.uri, null, null)
                    toast(t("Moved"))
                } catch (_: Exception) { toast(t("Copied, but couldn't remove the original")) }
                onRescan()
                onDismiss()
            }
        }
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .tvDialogOkGuard()
                .background(Color.Black.copy(alpha = if (tvP.isLight) 0.45f else 0.74f))
                .padding(horizontal = 36.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier
                    .widthIn(max = 920.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(30.dp))
                    .background(tvP.panel)
                    .border(1.dp, tvP.cardBorder, RoundedCornerShape(30.dp))
                    .padding(22.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left hero preview + 3 quick action pills.
                Column(
                    Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .focusGroup()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1A1628))
                            .border(1.dp, tvP.cardBorder, RoundedCornerShape(20.dp)),
                    ) {
                        if (bmp != null) {
                            Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon("movie", null, Modifier.size(38.dp), tint = Color.White.copy(alpha = 0.4f))
                            }
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f)),
                            ),
                        )
                        Row(
                            Modifier.align(Alignment.BottomStart).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (v.dur > 0) TvGlassChip(fmt(v.dur))
                            if (v.res.isNotBlank()) TvGlassChip(v.res)
                            if (v.size > 0) TvGlassChip(fmtSize(v.size))
                        }
                        if (fav) {
                            Box(
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.58f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon("favorite", null, Modifier.size(17.dp), tint = Color(0xFFFF5C8A))
                            }
                        }
                    }

                    Text(
                        v.name,
                        color = tvP.text,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (v.folder.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon("folder", null, Modifier.size(16.dp), tint = accent)
                            Text(
                                v.folder,
                                color = tvP.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    TvActionPill(
                        text = t("Play"),
                        icon = "play_arrow",
                        primary = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(playFocus)
                            .onPreviewKeyEvent { ev ->
                                if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                    ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                                ) {
                                    focusRightPane()
                                    true
                                } else false
                            },
                        height = 48.dp,
                        autoScroll = false,
                    ) {
                        onDismiss()
                        onPlay()
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvActionPill(
                            text = if (fav) t("Unfavorite") else t("Favorite"),
                            icon = if (fav) "heart_broken" else "favorite",
                            modifier = Modifier.weight(1f),
                            height = 44.dp,
                            autoScroll = false,
                        ) { scope.launch { store.toggleFav(v.uri.toString()) } }
                        TvActionPill(
                            text = t("Share"),
                            icon = "share",
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(shareFocus)
                                .onPreviewKeyEvent { ev ->
                                    if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                        ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                                    ) {
                                        focusRightPane()
                                        true
                                    } else false
                                },
                            height = 44.dp,
                            autoScroll = false,
                        ) {
                            val i = Intent(Intent.ACTION_SEND).apply {
                                type = "video/*"
                                putExtra(Intent.EXTRA_STREAM, v.uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            ctx.startActivity(Intent.createChooser(i, t("Share video")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                }

                // Right auto-scrolling list of remote-friendly menu actions.
                Column(
                    Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon("more_vert", null, Modifier.size(20.dp), tint = accent)
                        }
                        Text(
                            t("More"),
                            color = tvP.text,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TvDialogCloseBtn(onDismiss)
                    }

                    CompositionLocalProvider(LocalBringIntoViewSpec provides rightSpec) {
                        Column(
                            Modifier
                                .weight(1f)
                                .focusGroup()
                                .onPreviewKeyEvent { ev ->
                                    if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        when (ev.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_DPAD_UP,
                                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                lockRightScroll = false
                                                false
                                            }
                                            KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                runCatching { playFocus.requestFocus() }
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                }
                                .verticalScroll(rightScroll)
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            var rIdx = 0
                            @Composable
                            fun menuEntry(
                                icon: String,
                                label: String,
                                accentIcon: Boolean = false,
                                danger: Boolean = false,
                                onClick: () -> Unit,
                            ) {
                                val myIdx = rIdx++
                                TvMenuRow(
                                    icon = icon,
                                    label = label,
                                    accentIcon = accentIcon,
                                    danger = danger,
                                    modifier = Modifier.focusRequester(rightReqs[myIdx.coerceAtMost(rightReqs.lastIndex)]),
                                    autoScroll = false,
                                    onFocused = { lastRightIdx = myIdx },
                                    onClick = onClick,
                                )
                            }
                            menuEntry("info", t("Details"), accentIcon = true) { details = true }
                            menuEntry("edit", t("Rename")) {
                                newName = v.name
                                renaming = true
                            }
                            menuEntry("image", t("Cover image")) {
                                coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            if (hasCover) {
                                menuEntry("delete", t("Remove cover image")) {
                                    coverFile.delete()
                                    ThumbCache.invalidate(v.id)
                                }
                            }
                            menuEntry("content_copy", t("Copy to folder…")) {
                                copyMode = true
                                destPicker.launch(null)
                            }
                            menuEntry("drive_file_move", t("Move to folder…")) {
                                copyMode = false
                                destPicker.launch(null)
                            }
                            if (v.path.isNotEmpty()) {
                                menuEntry("visibility_off", t("Hide this folder")) {
                                    scope.launch { store.toggleBlacklist(v.path) }
                                    onDismiss()
                                }
                            }
                            if (inHistory) {
                                menuEntry("history", t("Remove from history")) {
                                    scope.launch { store.removeProgress(v.uri.toString()) }
                                    onDismiss()
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            menuEntry("delete", t("Delete from device"), danger = true) {
                                confirmDel = true
                            }
                            rightItemCount = rIdx
                        }
                    }
                }
            }
        }
    }

    if (renaming) {
        val doRename: () -> Unit = {
            renaming = false
            val clean = newName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "")
            if (clean.isNotEmpty()) {
                val ext = realName().substringAfterLast('.', v.ext.lowercase())
                renameNow(ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, "$clean.$ext") })
            }
        }
        Dialog({ renaming = false }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(tvP.panel)
                        .border(1.dp, tvP.cardBorder, RoundedCornerShape(28.dp))
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(t("Rename video"), color = tvP.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TvTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = t("Name"),
                        leadingIcon = "edit",
                        imeAction = ImeAction.Done,
                        accent = accent,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                        TvActionPill(t("Cancel"), height = 44.dp) { renaming = false }
                        TvActionPill(t("Rename"), "check", primary = true, height = 44.dp, onClick = doRename)
                    }
                }
            }
        }
    }

    busy?.let { msg ->
        Dialog({ }, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(tvP.panel)
                    .border(1.dp, tvP.cardBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    CircularProgressIndicator(Modifier.size(32.dp), color = accent, strokeWidth = 3.5.dp)
                    Text(msg, color = tvP.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (details) TvVideoDetailsDialog(v, prefs) { details = false }

    if (confirmDel) {
        val doDelete = {
            confirmDel = false
            if (Build.VERSION.SDK_INT >= 30) {
                try {
                    delLauncher.launch(
                        IntentSenderRequest.Builder(
                            MediaStore.createDeleteRequest(ctx.contentResolver, listOf(v.uri)).intentSender,
                        ).build(),
                    )
                } catch (_: Exception) { pebbleToast(ctx, t("Couldn't delete")) }
            } else pebbleToast(ctx, t("Delete needs Android 11 or newer"))
        }
        AlertDialog(
            onDismissRequest = { confirmDel = false },
            title = { Text(t("Delete this video?")) },
            text = { Text(t("The file is removed from your phone. Android will ask you to confirm.")) },
            confirmButton = { TextButton(doDelete) { Text(t("Delete"), color = cs.error) } },
            dismissButton = { TextButton({ confirmDel = false }) { Text(t("Cancel")) } },
        )
    }
}

/** Centered widescreen Android TV folder menu (replaces phone bottom sheet on TV). */
@Composable
fun TvFolderMenuDialog(
    path: String,
    videos: List<Video>,
    prefs: Prefs,
    store: Store,
    onPlay: (Video, List<Video>) -> Unit,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val scope = rememberCoroutineScope()
    val vids = remember(path, videos) {
        videos.filter { it.path.startsWith(path) }.sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) }
    }
    val name = path.trimEnd('/').substringAfterLast('/').ifBlank { t("Videos") }
    var details by remember { mutableStateOf(false) }
    val playAllFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { playAllFocus.requestFocus() }
    }

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .tvDialogOkGuard()
                .background(Color.Black.copy(alpha = if (tvP.isLight) 0.45f else 0.74f))
                .padding(horizontal = 36.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(30.dp))
                    .background(tvP.panel)
                    .border(1.dp, tvP.cardBorder, RoundedCornerShape(30.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon("folder", null, Modifier.size(28.dp), tint = accent)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(name, color = tvP.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(videoCount(vids.size) + " · ${fmtSize(vids.sumOf { it.size })}", color = tvP.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    TvDialogCloseBtn(onDismiss)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvActionPill(
                        t("Play all"),
                        "play_arrow",
                        primary = true,
                        modifier = Modifier.weight(1f).focusRequester(playAllFocus),
                        height = 46.dp,
                        autoScroll = false,
                    ) {
                        onDismiss()
                        vids.firstOrNull()?.let { onPlay(it, vids) }
                    }
                    TvActionPill(t("Shuffle"), "shuffle", modifier = Modifier.weight(1f), height = 46.dp, autoScroll = false) {
                        val l = vids.shuffled()
                        onDismiss()
                        l.firstOrNull()?.let { onPlay(it, l) }
                    }
                    TvActionPill(t("Open"), "folder_open", modifier = Modifier.weight(1f), height = 46.dp, autoScroll = false) {
                        onDismiss()
                        onOpen()
                    }
                }
                TvMenuRow("info", t("Details"), accentIcon = true, autoScroll = false) { details = true }
                TvMenuRow("visibility_off", t("Hide this folder"), autoScroll = false) {
                    scope.launch {
                        vids.map { it.path }.distinct().filter { it !in prefs.blacklist }.forEach { store.toggleBlacklist(it) }
                    }
                    onDismiss()
                }
            }
        }
    }

    if (details) TvFolderDetailsDialog(name, path, vids) { details = false }
}

/**
 * Centered widescreen Android TV Video Details dialog.
 * Every stat tile and metadata info row is D-pad focusable for preview with smooth auto-scroll
 * (no unnecessary action button required on read-only information items).
 */
@Composable
fun TvVideoDetailsDialog(v: Video, prefs: Prefs, onClose: () -> Unit) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val ctx = LocalContext.current
    val bmp = rememberThumb(v)
    val key = v.uri.toString()
    val prog = prefs.progress[key]
    val fav = key in prefs.favs
    val added = remember(v.added) {
        if (v.added <= 0L) "-"
        else SimpleDateFormat("d MMM yyyy, HH:mm", appLocale()).format(
            Date(if (v.added < 100_000_000_000L) v.added * 1000 else v.added),
        )
    }
    val place = v.path.ifEmpty { v.folder }
    val info by produceState<VideoInfo?>(null, v.id) {
        val t0 = System.currentTimeMillis()
        val r = loadVideoInfo(ctx, v)
        delay((260 - (System.currentTimeMillis() - t0)).coerceAtLeast(0))
        value = r
    }
    val copyFocus = remember { FocusRequester() }
    val infoScroll = rememberScrollState()
    val firstInfoReq = remember { FocusRequester() }
    var lastInfoReq by remember { mutableStateOf<FocusRequester?>(null) }
    var lockInfoScroll by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val infoSpec = remember(density) {
        EdgeMarginBringIntoViewSpec(
            marginPx = with(density) { 20.dp.toPx() },
            lockScroll = { lockInfoScroll },
        )
    }
    LaunchedEffect(lockInfoScroll) {
        if (lockInfoScroll) {
            delay(180)
            lockInfoScroll = false
        }
    }
    fun focusInfoRight() {
        val target = lastInfoReq ?: firstInfoReq
        if (infoScroll.value > 0) lockInfoScroll = true
        if (runCatching { target.requestFocus() }.isFailure) {
            runCatching { firstInfoReq.requestFocus() }
        }
    }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (tvP.isLight) 0.45f else 0.78f))
                .padding(horizontal = 36.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                Modifier
                    .widthIn(max = 940.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(30.dp))
                    .background(tvP.panel)
                    .border(1.dp, tvP.cardBorder, RoundedCornerShape(30.dp))
                    .padding(22.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                // Left column: artwork, title, and 3 focusable preview stat cards.
                Column(
                    Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF1A1628))
                            .border(1.dp, tvP.cardBorder, RoundedCornerShape(20.dp)),
                    ) {
                        if (bmp != null) {
                            Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon("movie", null, Modifier.size(38.dp), tint = Color.White.copy(alpha = 0.4f))
                            }
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f)),
                            ),
                        )
                        Row(Modifier.align(Alignment.BottomStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TvGlassChip(fmt(v.dur))
                            TvGlassChip(fmtSize(v.size))
                            if (v.res.isNotEmpty()) TvGlassChip(v.res)
                        }
                    }

                    Text(
                        v.name,
                        color = tvP.text,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvDetailStat("schedule", fmt(v.dur), t("Length"), Modifier.weight(1f))
                        TvDetailStat("hard_drive", fmtSize(v.size), t("Size"), Modifier.weight(1f))
                        TvDetailStat("movie", v.res.ifEmpty { "-" }, t("Resolution"), Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(2.dp))
                    TvActionPill(
                        t("Copy location"),
                        "content_copy",
                        primary = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(copyFocus)
                            .onPreviewKeyEvent { ev ->
                                if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                    ev.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                                ) {
                                    focusInfoRight()
                                    true
                                } else false
                            },
                        height = 46.dp,
                        autoScroll = false,
                    ) {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("Pebble", place))
                        pebbleToast(ctx, t("Copied"))
                    }
                }

                // Right column: auto-scrolling D-pad focusable read-only metadata preview list.
                Column(
                    Modifier
                        .weight(0.58f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon("info", null, Modifier.size(20.dp), tint = accent)
                        }
                        Text(
                            t("Details"),
                            color = tvP.text,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        TvDialogCloseBtn(onClose)
                    }

                    val loadedInfo = info
                    if (loadedInfo == null) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(44.dp), color = accent, strokeWidth = 4.dp)
                        }
                    } else {
                        CompositionLocalProvider(
                            LocalBringIntoViewSpec provides infoSpec,
                            LocalTvPaneTracker provides { r -> lastInfoReq = r },
                        ) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .focusGroup()
                                    .onPreviewKeyEvent { ev ->
                                        if (ev.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                            when (ev.nativeKeyEvent.keyCode) {
                                                KeyEvent.KEYCODE_DPAD_UP,
                                                KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                    lockInfoScroll = false
                                                    false
                                                }
                                                KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                    runCatching { copyFocus.requestFocus() }
                                                    true
                                                }
                                                else -> false
                                            }
                                        } else false
                                    }
                                    .verticalScroll(infoScroll)
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val firstMod = Modifier.focusRequester(firstInfoReq)
                                var markedFirst = false
                                fun nextMod(): Modifier = if (!markedFirst) { markedFirst = true; firstMod } else Modifier
                                loadedInfo.resolution?.let { TvDetailInfoRow("hd", t("Resolution"), it, nextMod()) }
                                loadedInfo.video?.let { TvDetailInfoRow("smart_display", t("Video"), it, nextMod()) }
                                TvDetailInfoRow(
                                    "music_note",
                                    t("Audio"),
                                    if (loadedInfo.audio.isEmpty()) t("No audio track") else loadedInfo.audio.joinToString("\n"),
                                    nextMod(),
                                )
                                TvDetailInfoRow(
                                    "closed_caption",
                                    t("Subtitles in the file"),
                                    if (loadedInfo.subs.isEmpty()) t("None built in") else loadedInfo.subs.joinToString("\n"),
                                    nextMod(),
                                )
                                loadedInfo.container?.let { TvDetailInfoRow("movie", t("Container"), it, nextMod()) }
                                loadedInfo.storage?.let { TvDetailInfoRow("hard_drive", t("Storage"), it, nextMod()) }
                                TvDetailInfoRow("folder", t("Location"), place, nextMod())
                                TvDetailInfoRow("calendar_month", t("Added"), added, nextMod())
                                loadedInfo.modified?.let { TvDetailInfoRow("edit", t("Modified"), it, nextMod()) }
                                TvDetailInfoRow("favorite", t("Favorite"), if (fav) t("Yes, pinned in Favorites") else t("No"), nextMod())
                                TvDetailInfoRow(
                                    "history",
                                    t("Watched"),
                                    if (prog == null || prog.dur <= 0) t("Not started")
                                    else t("{0} of {1} · {2}%", fmt(prog.pos), fmt(prog.dur), (prog.pos * 100 / prog.dur).coerceIn(0, 100)),
                                    nextMod(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Centered widescreen Android TV Folder Details dialog with focusable preview rows. */
@Composable
fun TvFolderDetailsDialog(name: String, path: String, vids: List<Video>, onClose: () -> Unit) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val ctx = LocalContext.current
    val longest = vids.maxByOrNull { it.dur }
    val subs = vids.map { it.path }.distinct().count { it != path }

    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (tvP.isLight) 0.45f else 0.78f))
                .padding(horizontal = 36.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clip(RoundedCornerShape(30.dp))
                    .background(tvP.panel)
                    .border(1.dp, tvP.cardBorder, RoundedCornerShape(30.dp))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon("folder", null, Modifier.size(24.dp), tint = accent) }
                    Column(Modifier.weight(1f)) {
                        Text(name, color = tvP.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t("Folder"), color = tvP.textMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    TvDialogCloseBtn(onClose)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvDetailStat("movie", "${vids.size}", t("Videos"), Modifier.weight(1f))
                    TvDetailStat("hard_drive", fmtSize(vids.sumOf { it.size }), t("Size"), Modifier.weight(1f))
                    TvDetailStat("schedule", fmt(vids.sumOf { it.dur }), t("Length"), Modifier.weight(1f))
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvDetailInfoRow("folder", t("Location"), path.ifEmpty { "/" })
                    TvDetailInfoRow("folder_open", t("Subfolders"), if (subs == 0) t("None") else "$subs")
                    if (longest != null) TvDetailInfoRow("schedule", t("Longest video"), "${longest.name} · ${fmt(longest.dur)}")
                }
                TvActionPill(t("Copy location"), "content_copy", primary = true, modifier = Modifier.fillMaxWidth(), height = 46.dp) {
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                        .setPrimaryClip(ClipData.newPlainText("Pebble", path.ifEmpty { "/" }))
                    pebbleToast(ctx, t("Copied"))
                }
            }
        }
    }
}

@Composable
private fun TvMenuRow(
    icon: String,
    label: String,
    accentIcon: Boolean = false,
    danger: Boolean = false,
    modifier: Modifier = Modifier,
    autoScroll: Boolean = true,
    onFocused: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val tvP = rememberTvPalette()
    val lowRam = LocalLowRam.current
    val cs = MaterialTheme.colorScheme
    val accent = if (danger) {
        if (tvP.isLight) Color(0xFFC62828) else Color(0xFFD32F2F)
    } else cs.primary
    val dangerIdleFg = if (tvP.isLight) Color(0xFFC62828) else Color(0xFFFFB4AB)
    var focused by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(
        targetValue = if (focused && !lowRam) 1.018f else 1f,
        animationSpec = if (lowRam) tween(0) else spring(dampingRatio = 0.76f, stiffness = 420f),
        label = "tvMenuRowSc",
    )
    val bg by animateColorAsState(
        targetValue = when {
            focused -> accent
            danger -> cs.errorContainer.copy(alpha = if (tvP.isLight) 0.55f else 0.24f)
            else -> tvP.card
        },
        animationSpec = tween(if (lowRam) 0 else 130),
        label = "tvMenuRowBg",
    )
    val fg = when {
        focused -> Color.White
        danger -> dangerIdleFg
        else -> tvP.text
    }

    Row(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = sc
                scaleY = sc
            }
            .onFocusChanged {
                val now = it.isFocused || it.hasFocus
                focused = now
                if (now) onFocused?.invoke()
            }
            .let { m -> if (autoScroll) m.tvAutoScroll(focused, extraPadDp = 16) else m }
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(18.dp),
                accent = accent,
                idleBorder = if (danger) accent.copy(alpha = if (tvP.isLight) 0.35f else 0.45f) else tvP.cardBorder,
                borderWidth = 2.dp,
            )
            .tvClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        focused -> Color.White.copy(alpha = 0.22f)
                        accentIcon || danger -> accent.copy(alpha = if (tvP.isLight) 0.16f else 0.28f)
                        else -> tvP.chipBg
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                null,
                Modifier.size(20.dp),
                tint = when {
                    focused -> Color.White
                    danger -> dangerIdleFg
                    accentIcon -> accent
                    else -> tvP.text
                },
            )
        }
        Text(
            label,
            color = fg,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (focused) {
            Icon("chevron_right", null, Modifier.size(20.dp), tint = Color.White)
        }
    }
}

/** D-pad focusable stat card used in TV Details dialogs so users can inspect every number cleanly. */
@Composable
private fun TvDetailStat(icon: String, value: String, label: String, modifier: Modifier = Modifier) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) accent.copy(alpha = if (tvP.isLight) 0.14f else 0.24f) else tvP.card)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(18.dp),
                accent = accent,
                idleBorder = tvP.cardBorder,
                borderWidth = 2.dp,
            )
            .focusable()
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, Modifier.size(18.dp), tint = accent)
        Text(
            value,
            color = tvP.text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            label,
            color = tvP.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** D-pad focusable read-only metadata row (no action button) with clean scroll-tracked focus. */
@Composable
private fun TvDetailInfoRow(icon: String, label: String, value: String, modifier: Modifier = Modifier) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    val tracker = LocalTvPaneTracker.current
    val req = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .focusRequester(req)
            .onFocusChanged {
                val now = it.isFocused || it.hasFocus
                focused = now
                if (now) tracker?.invoke(req)
            }
            .clip(RoundedCornerShape(18.dp))
            .background(if (focused) accent.copy(alpha = if (tvP.isLight) 0.12f else 0.20f) else tvP.card)
            .tvFocusHalo(
                focused = focused,
                shape = RoundedCornerShape(18.dp),
                accent = accent,
                idleBorder = tvP.cardBorder,
                borderWidth = 2.dp,
            )
            .focusable()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (focused) accent else tvP.chipBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = if (focused) Color.White else accent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                color = if (focused) accent else tvP.textMuted,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                value,
                color = tvP.text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TvDialogCloseBtn(onClick: () -> Unit) {
    val tvP = rememberTvPalette()
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .size(42.dp)
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .clip(CircleShape)
            .background(if (focused) accent else tvP.chipBg)
            .tvFocusHalo(focused = focused, shape = CircleShape, accent = accent, idleBorder = tvP.cardBorder, borderWidth = 2.dp)
            .tvClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon("close", t("Close"), Modifier.size(20.dp), tint = if (focused) Color.White else tvP.text)
    }
}

@Composable
private fun TvGlassChip(text: String) {
    Text(
        text,
        color = Color.White,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 11.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.62f))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    )
}

private fun Modifier.tvDialogOkGuard(): Modifier = composed {
    val openedAt = remember { SystemClock.uptimeMillis() }
    var armed by remember { mutableStateOf(false) }
    this.onPreviewKeyEvent { ev ->
        val native = ev.nativeKeyEvent
        val isOk = native.keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            native.keyCode == KeyEvent.KEYCODE_ENTER ||
            native.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
        if (!isOk || armed) return@onPreviewKeyEvent false
        if (native.action == KeyEvent.ACTION_DOWN &&
            native.repeatCount == 0 &&
            (SystemClock.uptimeMillis() - openedAt) >= 260L
        ) {
            armed = true
            false
        } else {
            // Swallow any trailing repeat ACTION_DOWN or ACTION_UP from the long-press that opened this dialog.
            true
        }
    }
}

private fun tvSaveCover(ctx: Context, src: Uri, out: File): Boolean = try {
    val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, src)) { dec, info, _ ->
        dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        dec.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 1280))
    }
    val w = bmp.width
    val h = bmp.height
    val tw = if (w * 9 > h * 16) h * 16 / 9 else w
    val th = if (w * 9 > h * 16) h else w * 9 / 16
    val crop = Bitmap.createBitmap(bmp, (w - tw) / 2, (h - th) / 2, tw, th)
    out.parentFile?.mkdirs()
    out.outputStream().use { crop.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    true
} catch (_: Exception) { false }

private fun tvCopyToTree(ctx: Context, src: Uri, tree: Uri, name: String): Boolean = try {
    val cr = ctx.contentResolver
    val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
    val dest = DocumentsContract.createDocument(cr, parent, cr.getType(src) ?: "video/*", name)
    if (dest == null) false else {
        cr.openInputStream(src)!!.use { i -> cr.openOutputStream(dest)!!.use { o -> i.copyTo(o) } }
        true
    }
} catch (_: Exception) { false }
