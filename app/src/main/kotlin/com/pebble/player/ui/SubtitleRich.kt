package com.pebble.player.ui

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.em

internal class RichCue(
    val annotated: AnnotatedString,
    val plainText: String,
    val align: Int? = null,
    val posX: Float? = null,
    val posY: Float? = null,
    val fade: FloatArray? = null,
)

private val NAMED_COLORS = mapOf(
    "white" to Color.White,
    "black" to Color.Black,
    "red" to Color(0xFFFF453A),
    "lime" to Color(0xFF32D74B),
    "green" to Color(0xFF30D158),
    "blue" to Color(0xFF0A84FF),
    "cyan" to Color(0xFF64D2FF),
    "aqua" to Color(0xFF64D2FF),
    "yellow" to Color(0xFFFFD60A),
    "magenta" to Color(0xFFFF375F),
    "fuchsia" to Color(0xFFFF375F),
    "orange" to Color(0xFFFF9F0A),
    "purple" to Color(0xFFBF5AF2),
    "pink" to Color(0xFFFF80AB),
    "gray" to Color(0xFF98989D),
    "grey" to Color(0xFF98989D),
    "silver" to Color(0xFFC7C7CC),
    "gold" to Color(0xFFFFC107),
    "brown" to Color(0xFFA2845E),
    "navy" to Color(0xFF1A237E),
    "teal" to Color(0xFF009688),
)

private val COLOR_ATTR_RE = Regex("color\\s*=\\s*[\"']?([^\"'\\s>]+)[\"']?", RegexOption.IGNORE_CASE)
private val FACE_ATTR_RE = Regex("face\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
private val SIZE_ATTR_RE = Regex("size\\s*=\\s*[\"']?(\\d+(?:\\.\\d+)?)(?:px|pt|%)?[\"']?", RegexOption.IGNORE_CASE)
private val STYLE_ATTR_RE = Regex("style\\s*=\\s*[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
private val VTT_TS_RE = Regex("^\\d{1,2}:\\d{2}(?::\\d{2})?\\.\\d{3}$")
private val ENTITY_NUM_HEX_RE = Regex("&#[xX]([0-9a-fA-F]+);")
private val ENTITY_NUM_DEC_RE = Regex("&#(\\d+);")
private val ATTR_SIMPLE_COLOR_RE = Regex("(?:^|;)\\s*color\\s*:\\s*([^;]+)", RegexOption.IGNORE_CASE)
private val ATTR_BG_COLOR_RE = Regex("(?:^|;)\\s*background(?:-color)?\\s*:\\s*([^;]+)", RegexOption.IGNORE_CASE)
private val ASS_HEX_RE = Regex("&[hH]([0-9a-fA-F]{1,8})&?")

internal fun decodeHtmlEntities(input: String): String {
    if (!input.contains('&')) return input
    var s = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&nbsp;", "\u00A0")
        .replace("&lrm;", "")
        .replace("&rlm;", "")
        .replace("&mdash;", "\u2014")
        .replace("&ndash;", "\u2013")
        .replace("&hellip;", "\u2026")
    s = ENTITY_NUM_HEX_RE.replace(s) { m ->
        m.groupValues[1].toIntOrNull(16)?.let { code ->
            runCatching { String(Character.toChars(code)) }.getOrNull()
        } ?: m.value
    }
    s = ENTITY_NUM_DEC_RE.replace(s) { m ->
        m.groupValues[1].toIntOrNull()?.let { code ->
            runCatching { String(Character.toChars(code)) }.getOrNull()
        } ?: m.value
    }
    return s
}

internal fun parseHtmlColorAttr(tag: String): Color? {
    val raw = COLOR_ATTR_RE.find(tag)?.groupValues?.getOrNull(1) ?: return null
    return parseWebColor(raw)
}

internal fun parseHtmlFaceAttr(tag: String): String? =
    FACE_ATTR_RE.find(tag)?.groupValues?.getOrNull(1)?.trim()

private fun parseWebColor(raw: String): Color? {
    val s = raw.trim().lowercase()
    NAMED_COLORS[s]?.let { return it }
    if (s.startsWith("#")) {
        val hex = s.drop(1)
        return when (hex.length) {
            3 -> {
                val r = hex[0].digitToIntOrNull(16)?.times(17) ?: return null
                val g = hex[1].digitToIntOrNull(16)?.times(17) ?: return null
                val b = hex[2].digitToIntOrNull(16)?.times(17) ?: return null
                Color(r, g, b)
            }
            6 -> hex.toLongOrNull(16)?.let { Color(0xFF000000L or it) }
            8 -> hex.toLongOrNull(16)?.let {
                val r = ((it shr 24) and 0xFF).toInt()
                val g = ((it shr 16) and 0xFF).toInt()
                val b = ((it shr 8) and 0xFF).toInt()
                val a = (it and 0xFF).toInt()
                Color(r, g, b, a)
            }
            else -> null
        }
    }
    if (s.startsWith("rgb(") || s.startsWith("rgba(")) {
        val inner = s.substringAfter('(').substringBefore(')').split(',').map { it.trim() }
        if (inner.size >= 3) {
            val r = inner[0].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val g = inner[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val b = inner[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val a = inner.getOrNull(3)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
            return Color(r / 255f, g / 255f, b / 255f, a)
        }
    }
    if (s.matches(Regex("[0-9a-f]{6}"))) {
        return s.toLongOrNull(16)?.let { Color(0xFF000000L or it) }
    }
    return null
}

private fun parseAssTagColor(raw: String, keepAlpha: Boolean = true): Color? {
    val hex = ASS_HEX_RE.find(raw)?.groupValues?.getOrNull(1)
        ?: raw.trim().removePrefix("&H").removePrefix("&h").removeSuffix("&").takeIf { it.isNotEmpty() }
        ?: return null
    val v = hex.toLongOrNull(16) ?: return null
    val a = if (hex.length > 6) 255 - ((v shr 24) and 0xFF).toInt() else 255
    val b = ((v shr 16) and 0xFF).toInt()
    val g = ((v shr 8) and 0xFF).toInt()
    val r = (v and 0xFF).toInt()
    return Color(r, g, b, if (keepAlpha) a else 255)
}

private fun parseAssTagAlpha(raw: String): Float? {
    val hex = raw.trim().removePrefix("&H").removePrefix("&h").removeSuffix("&")
    val v = hex.toIntOrNull(16) ?: return null
    return 1f - (v and 0xFF) / 255f
}

private fun parseMicroDvdColor(raw: String): Color? {
    val clean = raw.trim().removePrefix("$").removePrefix("#")
    val v = clean.toLongOrNull(16) ?: return null
    val b = ((v shr 16) and 0xFF).toInt()
    val g = ((v shr 8) and 0xFF).toInt()
    val r = (v and 0xFF).toInt()
    return Color(r, g, b)
}

private fun guessFontFamily(name: String): FontFamily? {
    val n = name.lowercase()
    return when {
        n.contains("mono") || n.contains("courier") || n.contains("consolas") -> FontFamily.Monospace
        n.contains("serif") && !n.contains("sans") || n.contains("georgia") || n.contains("times") -> FontFamily.Serif
        n.contains("script") || n.contains("cursive") || n.contains("hand") || n.contains("comic") -> FontFamily.Cursive
        else -> null
    }
}

private data class RichState(
    var bold: Boolean = false,
    var italic: Boolean = false,
    var underline: Boolean = false,
    var strike: Boolean = false,
    var color: Color? = null,
    var bg: Color? = null,
    var scale: Float = 1f,
    var font: FontFamily? = null,
    var alpha: Float = 1f,
) {
    fun toSpan(keepColors: Boolean): SpanStyle? {
        val deco = when {
            underline && strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
            underline -> TextDecoration.Underline
            strike -> TextDecoration.LineThrough
            else -> null
        }
        val fg = if (keepColors) color?.let { it.copy(alpha = (it.alpha * alpha).coerceIn(0f, 1f)) } else null
        val bgc = if (keepColors) bg?.let { it.copy(alpha = (it.alpha * alpha).coerceIn(0f, 1f)) } else null
        val fs = if (scale != 1f && scale in 0.4f..2.6f) scale.em else androidx.compose.ui.unit.TextUnit.Unspecified
        if (!bold && !italic && deco == null && fg == null && bgc == null && font == null && scale == 1f) return null
        return SpanStyle(
            fontWeight = if (bold) FontWeight.Bold else null,
            fontStyle = if (italic) FontStyle.Italic else null,
            textDecoration = deco,
            color = fg ?: Color.Unspecified,
            background = bgc ?: Color.Unspecified,
            fontSize = fs,
            fontFamily = font,
        )
    }
}

internal fun parseRichCue(raw: CharSequence, keepColors: Boolean = true): RichCue {
    val text = raw.toString()
    val hasMarkup = text.contains('<') || text.contains('{') || text.contains('&') || text.contains("\\N") || text.contains("\\n") || text.contains("\\h")
    if (!hasMarkup) {
        val ann = buildAnnotatedString {
            append(text)
            if (raw is Spanned) {
                applySpannedStyles(raw, keepColors, this)
            }
        }
        return RichCue(annotated = ann, plainText = text)
    }

    var align: Int? = null
    var posX: Float? = null
    var posY: Float? = null
    var fade: FloatArray? = null

    val stateStack = ArrayDeque<RichState>()
    var cur = RichState()
    val plainBuilder = StringBuilder()

    val ann = buildAnnotatedString {
        var runStart = 0
        fun flush() {
            if (length > runStart) {
                cur.toSpan(keepColors)?.let { addStyle(it, runStart, length) }
                runStart = length
            }
        }

        fun pushState() {
            stateStack.addLast(cur.copy())
        }

        fun popState() {
            cur = if (stateStack.isNotEmpty()) stateStack.removeLast() else RichState()
        }

        fun applyBraceBlock(block: String) {
            val trimmed = block.trim()
            if (trimmed.isEmpty()) return
            if (trimmed.startsWith("\\")) {
                var depth = 0
                val tags = ArrayList<String>()
                val buf = StringBuilder()
                var started = false
                for (ch in trimmed) {
                    if (ch == '(') depth++ else if (ch == ')') depth = (depth - 1).coerceAtLeast(0)
                    if (ch == '\\' && depth == 0) {
                        if (started) tags += buf.toString()
                        buf.setLength(0)
                        started = true
                    } else if (started) buf.append(ch)
                }
                if (started) tags += buf.toString()
                for (rawTag in tags) {
                    val t = rawTag.trim()
                    when {
                        t.startsWith("an") -> t.drop(2).toIntOrNull()?.let { if (it in 1..9) align = it }
                        t.startsWith("a") && t.drop(1).toIntOrNull() != null -> {
                            align = when (t.drop(1).toInt()) {
                                in 1..3 -> t.drop(1).toInt()
                                in 5..7 -> t.drop(1).toInt() - 5 + 7
                                in 9..11 -> t.drop(1).toInt() - 9 + 4
                                else -> 2
                            }
                        }
                        t.startsWith("pos(") -> {
                            val parts = t.substringAfter('(').substringBefore(')').split(',').map { it.trim().toFloatOrNull() }
                            if (parts.size >= 2 && parts[0] != null && parts[1] != null) {
                                posX = (parts[0]!! / 12.8f).takeIf { parts[0]!! > 100f } ?: parts[0]
                                posY = (parts[1]!! / 7.2f).takeIf { parts[1]!! > 100f } ?: parts[1]
                            }
                        }
                        t.startsWith("fad(") -> {
                            val parts = t.substringAfter('(').substringBefore(')').split(',').map { it.trim().toLongOrNull() }
                            if (parts.size >= 2) {
                                val i1 = (parts[0] ?: 0L).toFloat()
                                val o1 = (parts[1] ?: 0L).toFloat()
                                fade = floatArrayOf(0f, 1f, 0f, 0f, i1, 5000f - o1, 5000f)
                            }
                        }
                        t.startsWith("b") -> t.drop(1).toIntOrNull()?.let { cur.bold = it > 0 } ?: run { cur.bold = true }
                        t.startsWith("i") -> t.drop(1).toIntOrNull()?.let { cur.italic = it > 0 } ?: run { cur.italic = true }
                        t.startsWith("u") -> t.drop(1).toIntOrNull()?.let { cur.underline = it > 0 } ?: run { cur.underline = true }
                        t.startsWith("s") && t.drop(1).toIntOrNull() != null -> cur.strike = t.drop(1).toInt() > 0
                        t.startsWith("1c") -> parseAssTagColor(t.drop(2), keepAlpha = true)?.let { cur.color = it }
                        t.startsWith("c") && !t.startsWith("clip") -> parseAssTagColor(t.drop(1), keepAlpha = true)?.let { cur.color = it }
                        t.startsWith("alpha") -> parseAssTagAlpha(t.drop(5))?.let { cur.alpha = it }
                        t.startsWith("1a") -> parseAssTagAlpha(t.drop(2))?.let { cur.alpha = it }
                        t.startsWith("fn") -> {
                            val fn = t.drop(2).trim()
                            cur.font = if (fn.isEmpty()) null else guessFontFamily(fn)
                        }
                        t.startsWith("fs") && !t.startsWith("fsc") && !t.startsWith("fsp") -> {
                            val size = t.drop(2).toFloatOrNull()
                            if (size != null && size > 0f) cur.scale = (size / 22f).coerceIn(0.6f, 2.2f)
                        }
                        t == "r" || t.startsWith("r") -> cur = RichState()
                    }
                }
                return
            }

            val lower = trimmed.lowercase()
            when {
                lower.startsWith("y:") -> {
                    val flags = lower.drop(2)
                    if (flags.contains('b')) cur.bold = true
                    if (flags.contains('i')) cur.italic = true
                    if (flags.contains('u')) cur.underline = true
                    if (flags.contains('s')) cur.strike = true
                }
                lower.startsWith("c:") -> parseMicroDvdColor(lower.drop(2))?.let { cur.color = it }
                lower.startsWith("s:") -> lower.drop(2).toFloatOrNull()?.let { cur.scale = (it / 20f).coerceIn(0.6f, 2.2f) }
                lower.startsWith("f:") -> cur.font = guessFontFamily(lower.drop(2))
            }
        }

        fun applyAngleTag(rawTag: String): Boolean {
            val trimmed = rawTag.trim()
            if (trimmed.isEmpty()) return false
            if (VTT_TS_RE.matches(trimmed)) return true
            val lower = trimmed.lowercase()
            val head = lower.substringBefore(' ').substringBefore('.')
            when {
                head == "b" -> { pushState(); cur.bold = true }
                head == "/b" -> popState()
                head == "i" -> { pushState(); cur.italic = true }
                head == "/i" -> popState()
                head == "u" -> { pushState(); cur.underline = true }
                head == "/u" -> popState()
                head == "s" || head == "strike" || head == "del" -> { pushState(); cur.strike = true }
                head == "/s" || head == "/strike" || head == "/del" -> popState()
                head == "br" || lower == "br/" || lower == "br /" -> { append('\n'); plainBuilder.append('\n') }
                head == "mark" -> { pushState(); cur.bg = Color(0x99FFD60A) }
                head == "/mark" -> popState()
                head == "font" -> {
                    pushState()
                    parseHtmlColorAttr(trimmed)?.let { cur.color = it }
                    parseHtmlFaceAttr(trimmed)?.let { cur.font = guessFontFamily(it) }
                    SIZE_ATTR_RE.find(trimmed)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.let { sz ->
                        cur.scale = when {
                            sz <= 7f -> (0.75f + sz * 0.1f).coerceIn(0.75f, 1.5f)
                            else -> (sz / 18f).coerceIn(0.65f, 2.2f)
                        }
                    }
                }
                head == "/font" -> popState()
                head == "span" -> {
                    pushState()
                    STYLE_ATTR_RE.find(trimmed)?.groupValues?.getOrNull(1)?.let { style ->
                        ATTR_SIMPLE_COLOR_RE.find(style)?.groupValues?.getOrNull(1)?.let { parseWebColor(it) }?.let { cur.color = it }
                        ATTR_BG_COLOR_RE.find(style)?.groupValues?.getOrNull(1)?.let { parseWebColor(it) }?.let { cur.bg = it }
                        if (style.contains("bold", true)) cur.bold = true
                        if (style.contains("italic", true)) cur.italic = true
                        if (style.contains("underline", true)) cur.underline = true
                        if (style.contains("line-through", true)) cur.strike = true
                    }
                }
                head == "/span" -> popState()
                head == "c" -> {
                    pushState()
                    val classes = lower.substringAfter('c').split('.').filter { it.isNotBlank() }
                    for (cls in classes) {
                        if (cls.startsWith("bg_")) {
                            NAMED_COLORS[cls.removePrefix("bg_")]?.let { cur.bg = it.copy(alpha = 0.8f) }
                        } else {
                            NAMED_COLORS[cls]?.let { cur.color = it }
                        }
                    }
                }
                head == "/c" -> popState()
                head == "v" -> {
                    pushState()
                    val classes = lower.substringAfter('v').substringBefore(' ').split('.').filter { it.isNotBlank() }
                    for (cls in classes) NAMED_COLORS[cls]?.let { cur.color = it }
                }
                head == "/v" -> popState()
                head == "lang" || head == "/lang" || head == "ruby" || head == "/ruby" || head == "rt" || head == "/rt" || head == "em" || head == "/em" || head == "strong" || head == "/strong" -> {
                    if (head == "em") { pushState(); cur.italic = true }
                    else if (head == "strong") { pushState(); cur.bold = true }
                    else if (head == "/em" || head == "/strong") popState()
                }
                else -> return false
            }
            return true
        }

        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '{' -> {
                    val close = text.indexOf('}', i)
                    if (close > i) {
                        val content = text.substring(i + 1, close)
                        val isTag = content.startsWith("\\") ||
                            content.lowercase().let { it.startsWith("y:") || it.startsWith("c:") || it.startsWith("s:") || it.startsWith("f:") || it.startsWith("p:") }
                        if (isTag) {
                            flush()
                            applyBraceBlock(content)
                            i = close + 1
                            continue
                        }
                    }
                    append(ch)
                    plainBuilder.append(ch)
                    i++
                }
                ch == '<' -> {
                    val close = text.indexOf('>', i)
                    if (close > i) {
                        val content = text.substring(i + 1, close)
                        flush()
                        if (applyAngleTag(content)) {
                            i = close + 1
                            continue
                        }
                    }
                    append(ch)
                    plainBuilder.append(ch)
                    i++
                }
                ch == '\\' && i + 1 < text.length && (text[i + 1] == 'N' || text[i + 1] == 'n') -> {
                    append('\n')
                    plainBuilder.append('\n')
                    i += 2
                }
                ch == '\\' && i + 1 < text.length && text[i + 1] == 'h' -> {
                    append('\u00A0')
                    plainBuilder.append('\u00A0')
                    i += 2
                }
                ch == '&' -> {
                    val semi = text.indexOf(';', i)
                    if (semi > i && semi - i <= 10) {
                        val ent = text.substring(i, semi + 1)
                        val decoded = decodeHtmlEntities(ent)
                        append(decoded)
                        plainBuilder.append(decoded)
                        i = semi + 1
                    } else {
                        append(ch)
                        plainBuilder.append(ch)
                        i++
                    }
                }
                else -> {
                    append(ch)
                    plainBuilder.append(ch)
                    i++
                }
            }
        }
        flush()
    }

    return RichCue(
        annotated = ann,
        plainText = plainBuilder.toString(),
        align = align,
        posX = posX,
        posY = posY,
        fade = fade,
    )
}

private fun applySpannedStyles(cs: Spanned, colors: Boolean, builder: AnnotatedString.Builder) {
    for (sp in cs.getSpans(0, cs.length, Any::class.java)) {
        val s = cs.getSpanStart(sp)
        val e = cs.getSpanEnd(sp)
        if (s < 0 || e <= s) continue
        val st: SpanStyle? = when (sp) {
            is ForegroundColorSpan -> if (colors) SpanStyle(color = Color(sp.foregroundColor)) else null
            is BackgroundColorSpan -> if (colors) SpanStyle(background = Color(sp.backgroundColor)) else null
            is UnderlineSpan -> SpanStyle(textDecoration = TextDecoration.Underline)
            is StrikethroughSpan -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            is StyleSpan -> when (sp.style) {
                Typeface.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                Typeface.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                Typeface.BOLD_ITALIC -> SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
                else -> null
            }
            else -> null
        }
        if (st != null) builder.addStyle(st, s, e)
    }
}
