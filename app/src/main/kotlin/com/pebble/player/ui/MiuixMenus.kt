package com.pebble.player.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pebble.player.data.Prefs
import com.pebble.player.data.Profile
import com.pebble.player.data.Video
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider as MiuixDivider
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator as MiuixLoading
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference as MiuixRadioPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet as MiuixBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog as MiuixWindowDialog
import java.text.SimpleDateFormat
import java.util.Date

@Composable
internal fun MiuixFilledBadge(icon: String, tint: Color, sizeDp: Int = 34) {
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp * 0.3f).dp)).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size((sizeDp * 0.56f).dp), tint = tint, fill = true)
    }
}

@Composable
internal fun MiuixStatTile(icon: String, value: String, label: String, modifier: Modifier = Modifier) {
    val mc = MiuixTheme.colorScheme
    MiuixCard(modifier = modifier, colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            MiuixFilledBadge(icon, mc.primary, 30)
            MiuixText(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = mc.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            MiuixText(label, fontSize = 11.sp, color = mc.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun MiuixExperimentalBadge(modifier: Modifier = Modifier) {
    val mc = MiuixTheme.colorScheme
    MiuixText(
        text = "Experimental",
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = mc.primary,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(mc.primary.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
internal fun MiuixExitDialog(onStay: () -> Unit, onExit: () -> Unit) {
    MiuixWindowDialog(
        show = true,
        title = t("Exit Pebble?"),
        summary = t("Do you want to close the app?"),
        onDismissRequest = onStay,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiuixTextButton(text = t("Stay"), onClick = onStay, modifier = Modifier.weight(1f))
            MiuixTextButton(
                text = t("Exit"),
                onClick = onExit,
                colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun MiuixSortSheet(current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    val opts = listOf(
        Triple("schedule", t("Recently added"), 0),
        Triple("sort_by_alpha", t("Name"), 1),
        Triple("timer", t("Duration"), 2),
        Triple("hard_drive", t("File size"), 3),
    )
    MiuixBottomSheet(
        show = true,
        title = t("Sort by"),
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MiuixCard(colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh)) {
                opts.forEachIndexed { idx, (ic, label, i) ->
                    val sel = current == i
                    MiuixRadioPreference(
                        title = label,
                        selected = sel,
                        startAction = { MiuixFilledBadge(ic, if (sel) mc.primary else mc.onSurfaceVariantSummary, 32) },
                        onClick = { onPick(i); onDismiss() },
                    )
                    if (idx < opts.lastIndex) MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                }
            }
            MiuixTextButton(text = t("Close"), onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun MiuixProfileDialog(p: Profile, onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    var cur by remember { mutableStateOf(p) }
    val mc = MiuixTheme.colorScheme
    MiuixWindowDialog(
        show = true,
        title = t("Your profile"),
        onDismissRequest = onDismiss,
        maxWidth = 460.dp,
        insideMargin = DpSize(18.dp, 18.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PhotoAvatar(cur, 88.dp) { cur = cur.copy(photo = it, emoji = "") }
            MiuixText(t("Tap the photo to change it"), fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
            MiuixTextField(
                value = cur.name,
                onValueChange = { cur = cur.copy(name = it.take(24)) },
                label = t("Name"),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (cur.photo.isNotEmpty()) {
                MiuixTextButton(text = t("Remove photo"), onClick = { cur = cur.copy(photo = "") }, modifier = Modifier.fillMaxWidth())
            }
            EmojiColorPicker(cur, compact = true) { cur = it }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixTextButton(text = t("Cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                MiuixTextButton(
                    text = t("Save"),
                    onClick = { onSave(cur) },
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun MiuixRenameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    MiuixWindowDialog(
        show = true,
        title = t("Rename video"),
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MiuixTextField(
                value = name,
                onValueChange = { name = it },
                label = t("Name"),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixTextButton(text = t("Cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
                MiuixTextButton(
                    text = t("Rename"),
                    onClick = { onRename(name) },
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun MiuixDeleteDialog(onDismiss: () -> Unit, onDelete: () -> Unit) {
    val mc = MiuixTheme.colorScheme
    MiuixWindowDialog(
        show = true,
        title = t("Delete this video?"),
        summary = t("The file is removed from your phone. Android will ask you to confirm."),
        onDismissRequest = onDismiss,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MiuixTextButton(text = t("Cancel"), onClick = onDismiss, modifier = Modifier.weight(1f))
            MiuixButton(
                onClick = onDelete,
                colors = MiuixButtonDefaults.buttonColors(color = mc.errorContainer),
                modifier = Modifier.weight(1f),
            ) {
                Icon("delete", null, Modifier.size(16.dp), tint = mc.error, fill = true)
                Spacer(Modifier.width(6.dp))
                MiuixText(t("Delete"), color = mc.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun MiuixBusyDialog(message: String) {
    MiuixWindowDialog(
        show = true,
        title = message,
        onDismissRequest = {},
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
            MiuixLoading()
        }
    }
}

@Composable
internal fun MiuixVideoDetailsDialog(v: Video, prefs: Prefs, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val mc = MiuixTheme.colorScheme
    val bmp = rememberThumb(v)
    val key = v.uri.toString()
    val prog = prefs.progress[key]
    val fav = key in prefs.favs
    val added = remember(v.added) {
        if (v.added <= 0L) "-" else SimpleDateFormat("d MMM yyyy, HH:mm", appLocale()).format(Date(if (v.added < 100_000_000_000L) v.added * 1000 else v.added))
    }
    val place = v.path.ifEmpty { v.folder }
    val info by produceState<VideoInfo?>(null, v.id) {
        val t0 = System.currentTimeMillis()
        val r = loadVideoInfo(ctx, v)
        delay((260 - (System.currentTimeMillis() - t0)).coerceAtLeast(0))
        value = r
    }

    MiuixWindowDialog(
        show = true,
        title = v.name,
        onDismissRequest = onClose,
        maxWidth = 460.dp,
        insideMargin = DpSize(18.dp, 18.dp),
    ) {
        if (info == null) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { MiuixLoading() }
        } else {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF141418))) {
                    if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Icon("movie", null, Modifier.align(Alignment.Center).size(36.dp), tint = Color.White.copy(alpha = 0.65f), fill = true)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000)))))
                    Row(Modifier.align(Alignment.BottomStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOfNotNull(fmt(v.dur), fmtSize(v.size), v.res.takeIf { it.isNotEmpty() }).forEach { chip ->
                            MiuixText(chip, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0x88000000)).padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiuixStatTile("schedule", fmt(v.dur), t("Length"), Modifier.weight(1f))
                    MiuixStatTile("hard_drive", fmtSize(v.size), t("Size"), Modifier.weight(1f))
                    MiuixStatTile("movie", v.res.ifEmpty { "-" }, t("Resolution"), Modifier.weight(1f))
                }
                MiuixCard(colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh)) {
                    info?.resolution?.let { MiuixInfoPair("hd", t("Resolution"), it) }
                    info?.video?.let { MiuixInfoPair("smart_display", t("Video"), it) }
                    info?.let { MiuixInfoPair("music_note", t("Audio"), if (it.audio.isEmpty()) t("No audio track") else it.audio.joinToString("\n")) }
                    info?.let { MiuixInfoPair("closed_caption", t("Subtitles in the file"), if (it.subs.isEmpty()) t("None built in") else it.subs.joinToString("\n")) }
                    info?.container?.let { MiuixInfoPair("movie", t("Container"), it) }
                    info?.storage?.let { MiuixInfoPair("hard_drive", t("Storage"), it) }
                    MiuixInfoPair("folder", t("Location"), place)
                    MiuixInfoPair("calendar_month", t("Added"), added)
                    info?.modified?.let { MiuixInfoPair("edit", t("Modified"), it) }
                    MiuixInfoPair("favorite", t("Favorite"), if (fav) t("Yes, pinned in Favorites") else t("No"))
                    MiuixInfoPair(
                        "history",
                        t("Watched"),
                        if (prog == null || prog.dur <= 0) t("Not started") else t("{0} of {1} · {2}%", fmt(prog.pos), fmt(prog.dur), (prog.pos * 100 / prog.dur).coerceIn(0, 100)),
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiuixTextButton(
                        text = t("Copy location"),
                        onClick = {
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Pebble", place))
                            pebbleToast(ctx, t("Copied"))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    MiuixTextButton(
                        text = t("Close"),
                        onClick = onClose,
                        colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun MiuixFolderDetailsDialog(name: String, path: String, vids: List<Video>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val mc = MiuixTheme.colorScheme
    val longest = vids.maxByOrNull { it.dur }
    val subs = vids.map { it.path }.distinct().count { it != path }
    MiuixWindowDialog(
        show = true,
        title = name,
        summary = t("Folder"),
        onDismissRequest = onClose,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiuixStatTile("movie", "${vids.size}", t("Videos"), Modifier.weight(1f))
                MiuixStatTile("hard_drive", fmtSize(vids.sumOf { it.size }), t("Size"), Modifier.weight(1f))
                MiuixStatTile("schedule", fmt(vids.sumOf { it.dur }), t("Length"), Modifier.weight(1f))
            }
            MiuixCard(colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh)) {
                MiuixInfoPair("folder", t("Location"), path.ifEmpty { "/" })
                MiuixInfoPair("folder_open", t("Subfolders"), if (subs == 0) t("None") else "$subs")
                if (longest != null) MiuixInfoPair("schedule", t("Longest video"), "${longest.name} · ${fmt(longest.dur)}")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixTextButton(
                    text = t("Copy location"),
                    onClick = {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Pebble", path.ifEmpty { "/" }))
                        pebbleToast(ctx, t("Copied"))
                    },
                    modifier = Modifier.weight(1f),
                )
                MiuixTextButton(text = t("Close"), onClick = onClose, colors = MiuixButtonDefaults.textButtonColorsPrimary(), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiuixInfoPair(icon: String, label: String, value: String) {
    val mc = MiuixTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MiuixFilledBadge(icon, mc.primary, 30)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MiuixText(label, fontSize = 11.sp, color = mc.onSurfaceVariantSummary)
            MiuixText(value, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = mc.onSurface, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun MiuixVideoMenuSheet(
    show: Boolean = true,
    v: Video,
    fav: Boolean,
    hasCover: Boolean,
    inHistory: Boolean,
    onPlay: () -> Unit,
    onToggleFav: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onPickCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onDetails: () -> Unit,
    onHideFolder: () -> Unit,
    onRemoveHistory: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val bmp = rememberThumb(v)
    MiuixBottomSheet(
        show = show,
        title = v.name,
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.width(88.dp).height(50.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF141418))) {
                    bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    if (bmp == null) Icon("movie", null, Modifier.align(Alignment.Center).size(22.dp), tint = Color.White.copy(alpha = 0.7f), fill = true)
                }
                Column(Modifier.weight(1f)) {
                    MiuixText(v.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = mc.onSurface)
                    MiuixText("${v.res.ifEmpty { "VIDEO" }} · ${fmtSize(v.size)}", fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiuixButton(onClick = { onDismiss(); onPlay() }, colors = MiuixButtonDefaults.buttonColorsPrimary(), modifier = Modifier.weight(1f)) {
                    Icon("play_arrow", null, Modifier.size(16.dp), tint = mc.onPrimary, fill = true)
                    Spacer(Modifier.width(4.dp))
                    MiuixText(t("Play"), fontSize = 12.sp, maxLines = 1, color = mc.onPrimary, fontWeight = FontWeight.SemiBold)
                }
                MiuixButton(onClick = onToggleFav, modifier = Modifier.weight(1f)) {
                    Icon(if (fav) "heart_broken" else "favorite", null, Modifier.size(16.dp), tint = if (fav) mc.primary else mc.onSurface, fill = true)
                    Spacer(Modifier.width(4.dp))
                    MiuixText(if (fav) t("Unfavorite") else t("Favorite"), fontSize = 11.sp, maxLines = 1, color = mc.onSurface)
                }
                MiuixButton(onClick = onShare, modifier = Modifier.weight(1f)) {
                    Icon("share", null, Modifier.size(16.dp), tint = mc.onSurface, fill = true)
                    Spacer(Modifier.width(4.dp))
                    MiuixText(t("Share"), fontSize = 12.sp, maxLines = 1, color = mc.onSurface)
                }
            }
            MiuixCard(colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh)) {
                MiuixArrowPreference(title = t("Rename"), startAction = { MiuixFilledBadge("edit", mc.primary, 32) }, onClick = onRename)
                MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                MiuixArrowPreference(title = t("Cover image"), startAction = { MiuixFilledBadge("image", mc.primary, 32) }, onClick = onPickCover)
                if (hasCover) {
                    MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                    MiuixArrowPreference(title = t("Remove cover image"), startAction = { MiuixFilledBadge("hide_image", mc.primary, 32) }, onClick = onRemoveCover)
                }
                MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                MiuixArrowPreference(title = t("Copy to folder…"), startAction = { MiuixFilledBadge("content_copy", mc.primary, 32) }, onClick = onCopy)
                MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                MiuixArrowPreference(title = t("Move to folder…"), startAction = { MiuixFilledBadge("drive_file_move", mc.primary, 32) }, onClick = onMove)
            }
            MiuixCard(colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh)) {
                MiuixArrowPreference(title = t("Details"), startAction = { MiuixFilledBadge("info", mc.primary, 32) }, onClick = onDetails)
                if (v.path.isNotEmpty()) {
                    MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                    MiuixArrowPreference(title = t("Hide this folder"), startAction = { MiuixFilledBadge("visibility_off", mc.primary, 32) }, onClick = onHideFolder)
                }
                if (inHistory) {
                    MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                    MiuixArrowPreference(title = t("Remove from history"), startAction = { MiuixFilledBadge("history", mc.primary, 32) }, onClick = onRemoveHistory)
                }
            }
            MiuixCard(colors = MiuixCardDefaults.defaultColors(color = mc.errorContainer.copy(alpha = 0.65f))) {
                MiuixArrowPreference(
                    title = t("Delete from device"),
                    startAction = { MiuixFilledBadge("delete", mc.error, 32) },
                    onClick = onDelete,
                )
            }
        }
    }
}

@Composable
internal fun MiuixFolderMenuSheet(
    show: Boolean = true,
    name: String,
    subtitle: String,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onOpen: () -> Unit,
    onDetails: () -> Unit,
    onHide: () -> Unit,
    onDismiss: () -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    MiuixBottomSheet(
        show = show,
        title = name,
        onDismissRequest = onDismiss,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiuixFilledBadge("folder", mc.primary, 40)
                Column(Modifier.weight(1f)) {
                    MiuixText(name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = mc.onSurface)
                    MiuixText(subtitle, fontSize = 12.sp, color = mc.onSurfaceVariantSummary)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiuixButton(onClick = { onDismiss(); onPlayAll() }, colors = MiuixButtonDefaults.buttonColorsPrimary(), modifier = Modifier.weight(1f)) {
                    Icon("play_arrow", null, Modifier.size(16.dp), tint = mc.onPrimary, fill = true)
                    Spacer(Modifier.width(4.dp))
                    MiuixText(t("Play all"), fontSize = 11.sp, maxLines = 1, color = mc.onPrimary, fontWeight = FontWeight.SemiBold)
                }
                MiuixButton(onClick = { onDismiss(); onShuffle() }, modifier = Modifier.weight(1f)) {
                    Icon("shuffle", null, Modifier.size(16.dp), tint = mc.onSurface, fill = true)
                    Spacer(Modifier.width(4.dp))
                    MiuixText(t("Shuffle"), fontSize = 11.sp, maxLines = 1, color = mc.onSurface)
                }
                MiuixButton(onClick = { onDismiss(); onOpen() }, modifier = Modifier.weight(1f)) {
                    Icon("folder_open", null, Modifier.size(16.dp), tint = mc.onSurface, fill = true)
                    Spacer(Modifier.width(4.dp))
                    MiuixText(t("Open"), fontSize = 11.sp, maxLines = 1, color = mc.onSurface)
                }
            }
            MiuixCard(colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh)) {
                MiuixArrowPreference(title = t("Details"), startAction = { MiuixFilledBadge("info", mc.primary, 32) }, onClick = onDetails)
                MiuixDivider(Modifier.padding(start = 58.dp, end = 16.dp))
                MiuixArrowPreference(title = t("Hide this folder"), startAction = { MiuixFilledBadge("visibility_off", mc.primary, 32) }, onClick = onHide)
            }
        }
    }
}
