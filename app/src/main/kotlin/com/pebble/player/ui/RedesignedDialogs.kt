package com.pebble.player.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pebble.player.data.Video
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.RotateLeft
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Translate
import top.yukonga.miuix.kmp.preference.RadioButtonPreference as MiuixRadioPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog as MiuixWindowDialog
import java.util.Locale

internal data class LangOption(
    val code: String,
    val nativeName: String,
    val englishName: String,
)

private val LANG_ENGLISH_NAMES = mapOf(
    "en" to "English",
    "id" to "Indonesian",
    "es" to "Spanish",
    "fr" to "French",
    "de" to "German",
    "pt" to "Portuguese",
    "it" to "Italian",
    "ru" to "Russian",
    "ja" to "Japanese",
    "ko" to "Korean",
    "zh" to "Chinese",
    "ar" to "Arabic",
    "hi" to "Hindi",
    "tr" to "Turkish",
    "vi" to "Vietnamese",
    "th" to "Thai",
    "nl" to "Dutch",
    "pl" to "Polish",
    "uk" to "Ukrainian",
    "ms" to "Malay",
)

internal fun allLangOptions(): List<LangOption> =
    Lang.order.zip(Lang.names).map { (code, native) ->
        LangOption(code, native, LANG_ENGLISH_NAMES[code] ?: Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH))
    }

@Composable
internal fun LanguageDialog(cur: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    if (LocalUiStyle.current == 1) {
        MiuixLanguageDialog(cur, onPick, onDismiss)
    } else {
        MaterialLanguageDialog(cur, onPick, onDismiss)
    }
}

@Composable
private fun MaterialLanguageDialog(cur: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var query by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val options = remember { allLangOptions() }
    val filtered = remember(query, options) {
        val q = query.trim()
        if (q.isEmpty()) options
        else options.filter {
            it.nativeName.contains(q, true) || it.englishName.contains(q, true) || it.code.contains(q, true)
        }
    }
    val deviceCode = remember { Locale.getDefault().language.let { if (it == "in") "id" else it } }
    val deviceLabel = remember(deviceCode) {
        val i = Lang.order.indexOf(deviceCode)
        if (i >= 0) "${Lang.names[i]} (${deviceCode.uppercase()})" else deviceCode.uppercase()
    }
    val activeLabel = remember(cur) {
        val i = Lang.order.indexOf(cur)
        if (i >= 0) Lang.names[i] else t("System default")
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            val wide = maxWidth > maxHeight
            val dialogMaxH = (maxHeight * if (wide) 0.92f else 0.84f).coerceAtLeast(320.dp)
            PAnim(shown, enter = fadeIn() + scaleIn(initialScale = 0.92f), exit = fadeOut() + scaleOut(targetScale = 0.94f)) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = cs.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    modifier = Modifier.widthIn(max = if (wide) 680.dp else 440.dp).fillMaxWidth().heightIn(max = dialogMaxH),
                ) {
                    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(cs.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon("text_fields", null, Modifier.size(24.dp), tint = cs.onPrimaryContainer)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(t("Language"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        Modifier.clip(RoundedCornerShape(50)).background(cs.primary.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text(activeLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = cs.primary, maxLines = 1)
                                    }
                                    Text("${options.size}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                }
                            }
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(cs.surfaceContainerHighest).clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon("close", t("Close"), Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                            }
                        }

                        Row(
                            Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceContainer).border(1.dp, cs.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon("search", null, Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Text(t("Search languages"), style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface, fontWeight = FontWeight.Medium),
                                    cursorBrush = SolidColor(cs.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (query.isNotEmpty()) {
                                Box(Modifier.size(36.dp).clip(CircleShape).clickable { query = "" }, contentAlignment = Alignment.Center) {
                                    Icon("close", t("Clear"), Modifier.size(18.dp), tint = cs.onSurfaceVariant)
                                }
                            }
                        }

                        if (query.isBlank()) {
                            val sysSelected = cur.isEmpty()
                            val sysBg by animateColorAsState(if (sysSelected) cs.primaryContainer else cs.surfaceContainer, label = "sysBg")
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(sysBg)
                                    .then(if (sysSelected) Modifier.border(1.5.dp, cs.primary.copy(alpha = 0.6f), RoundedCornerShape(18.dp)) else Modifier)
                                    .clickable { onPick(""); onDismiss() }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (sysSelected) cs.primary else cs.surfaceContainerHighest),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("AUTO", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = if (sysSelected) cs.onPrimary else cs.onSurfaceVariant)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(t("System default"), fontWeight = FontWeight.Bold, color = if (sysSelected) cs.onPrimaryContainer else cs.onSurface, maxLines = 1)
                                    Text(deviceLabel, style = MaterialTheme.typography.bodySmall, color = if (sysSelected) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant, maxLines = 1)
                                }
                                if (sysSelected) {
                                    Box(Modifier.size(28.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                                        Icon("check", null, Modifier.size(16.dp), tint = cs.onPrimary)
                                    }
                                }
                            }
                        }

                        Box(Modifier.weight(1f, fill = false).fillMaxWidth()) {
                            if (filtered.isEmpty()) {
                                Column(
                                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon("search", null, Modifier.size(32.dp), tint = cs.onSurfaceVariant.copy(alpha = 0.6f))
                                    Text(t("No results"), fontWeight = FontWeight.Bold, color = cs.onSurface)
                                    Text(t("Try another word."), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    contentPadding = PaddingValues(vertical = 2.dp),
                                ) {
                                    items(filtered, key = { it.code }) { opt ->
                                        val selected = cur == opt.code
                                        val rowBg by animateColorAsState(if (selected) cs.primaryContainer else cs.surfaceContainer, label = "langRow")
                                        Row(
                                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(rowBg)
                                                .then(if (selected) Modifier.border(1.dp, cs.primary.copy(alpha = 0.55f), RoundedCornerShape(16.dp)) else Modifier)
                                                .clickable { onPick(opt.code); onDismiss() }
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) cs.primary else cs.surfaceContainerHighest),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(opt.code.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = if (selected) cs.onPrimary else cs.onSurfaceVariant)
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(opt.nativeName, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (selected) cs.onPrimaryContainer else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(opt.englishName, style = MaterialTheme.typography.bodySmall, color = if (selected) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            if (selected) {
                                                Box(Modifier.size(28.dp).clip(CircleShape).background(cs.primary), contentAlignment = Alignment.Center) {
                                                    Icon("check", null, Modifier.size(16.dp), tint = cs.onPrimary)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (cur.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { onPick(""); onDismiss() },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(t("Reset"), fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier.height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary),
                            ) {
                                Text(t("Close"), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixLanguageDialog(cur: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val options = remember { allLangOptions() }
    val filtered = remember(query, options) {
        val q = query.trim()
        if (q.isEmpty()) options
        else options.filter {
            it.nativeName.contains(q, true) || it.englishName.contains(q, true) || it.code.contains(q, true)
        }
    }
    val deviceCode = remember { Locale.getDefault().language.let { if (it == "in") "id" else it } }
    val deviceLabel = remember(deviceCode) {
        val i = Lang.order.indexOf(deviceCode)
        if (i >= 0) "${Lang.names[i]} (${deviceCode.uppercase()})" else deviceCode.uppercase()
    }
    val activeLabel = remember(cur) {
        val i = Lang.order.indexOf(cur)
        if (i >= 0) Lang.names[i] else t("System default")
    }
    val mc = MiuixTheme.colorScheme
    val showState = remember { mutableStateOf(true) }

    MiuixWindowDialog(
        show = showState.value,
        title = t("Language"),
        summary = activeLabel,
        onDismissRequest = onDismiss,
        maxWidth = 440.dp,
        insideMargin = DpSize(18.dp, 18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MiuixTextField(
                value = query,
                onValueChange = { query = it },
                label = t("Search languages"),
                singleLine = true,
                leadingIcon = {
                    MiuixIcon(MiuixIcons.Search, contentDescription = null, modifier = Modifier.padding(start = 12.dp).size(18.dp), tint = mc.onSurfaceVariantActions)
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        MiuixIconButton(onClick = { query = "" }) {
                            MiuixIcon(MiuixIcons.Close, contentDescription = t("Clear"), modifier = Modifier.size(16.dp), tint = mc.onSurfaceVariantActions)
                        }
                    }
                } else null,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (query.isBlank()) {
                    item(key = "sys_default") {
                        MiuixCard(
                            colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh),
                            cornerRadius = 16.dp,
                        ) {
                            MiuixRadioPreference(
                                title = t("System default"),
                                summary = deviceLabel,
                                selected = cur.isEmpty(),
                                startAction = {
                                    Box(
                                        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                            .background(if (cur.isEmpty()) mc.primary else mc.surfaceContainerHighest),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MiuixText("AUTO", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (cur.isEmpty()) mc.onPrimary else mc.onSurfaceVariantSummary)
                                    }
                                },
                                onClick = { onPick(""); onDismiss() },
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MiuixIcon(MiuixIcons.Search, contentDescription = null, modifier = Modifier.size(28.dp), tint = mc.onSurfaceVariantSummary)
                            MiuixText(t("No results"), fontWeight = FontWeight.SemiBold, color = mc.onSurface)
                            MiuixText(t("Try another word."), fontSize = 13.sp, color = mc.onSurfaceVariantSummary)
                        }
                    }
                } else {
                    item(key = "lang_list_card") {
                        MiuixCard(
                            colors = MiuixCardDefaults.defaultColors(color = mc.surfaceContainerHigh),
                            cornerRadius = 16.dp,
                        ) {
                            filtered.forEach { opt ->
                                val selected = cur == opt.code
                                MiuixRadioPreference(
                                    title = opt.nativeName,
                                    summary = opt.englishName,
                                    selected = selected,
                                    startAction = {
                                        Box(
                                            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                                .background(if (selected) mc.primary else mc.surfaceContainerHighest),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            MiuixText(opt.code.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (selected) mc.onPrimary else mc.onSurfaceVariantSummary)
                                        }
                                    },
                                    onClick = { onPick(opt.code); onDismiss() },
                                )
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (cur.isNotEmpty()) {
                    MiuixTextButton(
                        text = t("Reset"),
                        onClick = { onPick(""); onDismiss() },
                        modifier = Modifier.weight(1f),
                    )
                }
                MiuixTextButton(
                    text = t("Close"),
                    onClick = onDismiss,
                    colors = MiuixButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun ReplayDialog(
    cur: Video,
    first: Video,
    queueSize: Int,
    onThis: () -> Unit,
    onFirst: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (LocalUiStyle.current == 1) {
        MiuixReplayDialog(cur, first, queueSize, onThis, onFirst, onDismiss)
    } else {
        MaterialReplayDialog(cur, first, queueSize, onThis, onFirst, onDismiss)
    }
}

@Composable
private fun MaterialReplayDialog(
    cur: Video,
    first: Video,
    queueSize: Int,
    onThis: () -> Unit,
    onFirst: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val canRestartQueue = queueSize > 1 && first.id != cur.id
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            val wide = maxWidth > maxHeight
            PAnim(shown, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut() + scaleOut(targetScale = 0.92f)) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = cs.surfaceContainerHigh,
                    tonalElevation = 8.dp,
                    modifier = Modifier.widthIn(max = if (wide) 680.dp else 430.dp).fillMaxWidth().heightIn(max = maxHeight * 0.94f),
                ) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(if (wide) 18.dp else 22.dp),
                        verticalArrangement = Arrangement.spacedBy(if (wide) 12.dp else 16.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(cs.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon("restart_alt", null, Modifier.size(26.dp), tint = cs.onPrimaryContainer)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(t("Replay"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    if (canRestartQueue) t("{0} videos · Finished", queueSize) else t("Finished"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Box(
                                Modifier.size(48.dp).clip(CircleShape).background(cs.surfaceContainerHighest).clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon("close", t("Close"), Modifier.size(20.dp), tint = cs.onSurfaceVariant)
                            }
                        }

                        if (wide && canRestartQueue) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ReplayMediaCard(cur, t("Replay this video"), t("THIS VIDEO"), true, onThis, Modifier.weight(1f))
                                ReplayMediaCard(first, t("Start from the first video"), t("FIRST VIDEO"), false, onFirst, Modifier.weight(1f))
                            }
                        } else {
                            ReplayMediaCard(cur, t("Replay this video"), t("THIS VIDEO"), true, onThis, Modifier.fillMaxWidth())
                            if (canRestartQueue) {
                                ReplayMediaCard(first, t("Start from the first video"), t("FIRST VIDEO"), false, onFirst, Modifier.fillMaxWidth())
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text(t("Close"), fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onThis,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1.4f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = cs.primary),
                            ) {
                                Icon("restart_alt", null, Modifier.size(18.dp), tint = cs.onPrimary)
                                Spacer(Modifier.width(6.dp))
                                Text(t("Replay"), fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReplayMediaCard(
    v: Video,
    title: String,
    badge: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val th = rememberThumb(v)
    val cardBg = if (primary) cs.primaryContainer.copy(alpha = 0.7f) else cs.surfaceContainer
    val borderColor = if (primary) cs.primary.copy(alpha = 0.65f) else cs.outlineVariant.copy(alpha = 0.45f)
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(cardBg).border(1.2.dp, borderColor, RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp)).background(Color(0xFF16161A))) {
            if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon("movie", null, Modifier.align(Alignment.Center).size(32.dp), tint = Color.White.copy(alpha = 0.6f))
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBD000000)))))
            Box(
                Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(50))
                    .background(if (primary) cs.primary else Color(0xAA000000))
                    .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
                Text(badge, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = if (primary) cs.onPrimary else Color.White, letterSpacing = 0.5.sp)
            }
            Box(
                Modifier.align(Alignment.Center).size(44.dp).clip(CircleShape).background(Color(0x88000000)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (primary) "restart_alt" else "play_arrow", null, Modifier.size(26.dp), tint = Color.White)
            }
            Text(
                fmt(v.dur),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xAA000000)).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.ExtraBold, color = if (primary) cs.onPrimaryContainer else cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(v.name, style = MaterialTheme.typography.bodySmall, color = if (primary) cs.onPrimaryContainer.copy(alpha = 0.78f) else cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = listOfNotNull(v.res.takeIf { it.isNotEmpty() }, fmtSize(v.size)).joinToString(" · ")
            Text(meta, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun MiuixReplayDialog(
    cur: Video,
    first: Video,
    queueSize: Int,
    onThis: () -> Unit,
    onFirst: () -> Unit,
    onDismiss: () -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val canRestartQueue = queueSize > 1 && first.id != cur.id
    val showState = remember { mutableStateOf(true) }

    MiuixWindowDialog(
        show = showState.value,
        title = t("Replay"),
        summary = if (canRestartQueue) t("{0} videos · Finished", queueSize) else t("Finished"),
        onDismissRequest = onDismiss,
        maxWidth = 440.dp,
        insideMargin = DpSize(18.dp, 18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MiuixReplayCard(cur, t("Replay this video"), t("THIS VIDEO"), true, onThis)
            if (canRestartQueue) {
                MiuixReplayCard(first, t("Start from the first video"), t("FIRST VIDEO"), false, onFirst)
            }
            Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixTextButton(
                    text = t("Close"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                MiuixButton(
                    onClick = onThis,
                    colors = MiuixButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1.3f),
                ) {
                    MiuixIcon(MiuixIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp), tint = mc.onPrimary)
                    Spacer(Modifier.width(6.dp))
                    MiuixText(t("Replay"), fontWeight = FontWeight.SemiBold, color = mc.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun MiuixReplayCard(
    v: Video,
    title: String,
    badge: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val mc = MiuixTheme.colorScheme
    val th = rememberThumb(v)
    MiuixCard(
        colors = MiuixCardDefaults.defaultColors(color = if (primary) mc.primaryContainer.copy(alpha = 0.35f) else mc.surfaceContainerHigh),
        cornerRadius = 18.dp,
        onClick = onClick,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp)).background(Color(0xFF141418))) {
                if (th != null) Image(th, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else MiuixIcon(MiuixIcons.Play, contentDescription = null, modifier = Modifier.align(Alignment.Center).size(30.dp), tint = Color.White.copy(alpha = 0.7f))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xBB000000)))))
                Box(
                    Modifier.align(Alignment.TopStart).padding(8.dp).clip(RoundedCornerShape(50))
                        .background(if (primary) mc.primary else Color(0xAA000000))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    MiuixText(badge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (primary) mc.onPrimary else Color.White)
                }
                Box(
                    Modifier.align(Alignment.Center).size(42.dp).clip(CircleShape).background(Color(0x88000000)),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(if (primary) MiuixIcons.RotateLeft else MiuixIcons.Play, contentDescription = null, modifier = Modifier.size(22.dp), tint = Color.White)
                }
                MiuixText(
                    fmt(v.dur),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xAA000000)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                MiuixText(title, fontWeight = FontWeight.SemiBold, color = mc.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MiuixText(v.name, fontSize = 13.sp, color = mc.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(v.res.takeIf { it.isNotEmpty() }, fmtSize(v.size)).joinToString(" · ")
                MiuixText(meta, fontSize = 11.sp, color = mc.onSurfaceVariantSummary, maxLines = 1)
            }
        }
    }
}
