package com.pebble.player.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextGeometricTransform

/** A parsed .ass / .ssa script: every dialogue line, ready to draw with the file's own styles, effects and animations. */
internal class AssScript(val items: List<SubItem>)

private class AssStyle(
    var fs: Float = 20f, var primary: Color = Color.White, var secondary: Color = Color(0xFFFF0000), var outline: Color = Color.Black, var back: Color = Color(0x80000000),
    var bold: Int = 0, var italic: Boolean = false, var underline: Boolean = false, var strike: Boolean = false,
    var borderStyle: Int = 1, var outlineW: Float = 2f, var shadow: Float = 0f, var font: String = "", var spacing: Float = 0f,
    var scx: Float = 1f, var scy: Float = 1f, var angle: Float = 0f,
    var align: Int = 2, var mL: Float = 10f, var mR: Float = 10f, var mV: Float = 10f,
)

/** Everything a tag can change (and \t can animate). Colors carry their own alpha. */
private class St(
    var fs: Float, var scx: Float, var scy: Float, var sp: Float,
    var c1: Color, var c2: Color, var c3: Color, var c4: Color,
    var bord: Float, var shx: Float, var shy: Float, var blur: Float,
    var frx: Float, var fry: Float, var frz: Float, var fax: Float, var fay: Float,
) {
    fun copy() = St(fs, scx, scy, sp, c1, c2, c3, c4, bord, shx, shy, blur, frx, fry, frz, fax, fay)
}

private fun baseSt(s: AssStyle) = St(s.fs, s.scx, s.scy, s.spacing, s.primary, s.secondary, s.outline, s.back, s.outlineW, s.shadow, s.shadow, 0f, 0f, 0f, s.angle, 0f, 0f)

private fun mix(a: Float, b: Float, p: Float) = a + (b - a) * p
private fun mixSt(a: St, b: St, p: Float) = St(
    mix(a.fs, b.fs, p), mix(a.scx, b.scx, p), mix(a.scy, b.scy, p), mix(a.sp, b.sp, p),
    colorLerp(a.c1, b.c1, p), colorLerp(a.c2, b.c2, p), colorLerp(a.c3, b.c3, p), colorLerp(a.c4, b.c4, p),
    mix(a.bord, b.bord, p), mix(a.shx, b.shx, p), mix(a.shy, b.shy, p), mix(a.blur, b.blur, p),
    mix(a.frx, b.frx, p), mix(a.fry, b.fry, p), mix(a.frz, b.frz, p), mix(a.fax, b.fax, p), mix(a.fay, b.fay, p),
)

private class Anim(val t1: Long, val t2: Long, val accel: Float, val to: St)

private class Run(
    val text: String, val bold: Int, val italic: Boolean, val underline: Boolean, val strike: Boolean, val font: FontFamily?,
    val st: St, val anims: List<Anim>, val kStart: Long, val kDur: Long, val kMode: Int, val draw: Int,
)

/** The run's look at [t] ms after the line started (\t animations applied). */
private fun Run.at(t: Long, dur: Long): St {
    var cur = st
    for (a in anims) {
        val t2 = if (a.t2 <= a.t1) dur else a.t2
        var p = if (t <= a.t1) 0f else if (t >= t2) 1f else (t - a.t1).toFloat() / (t2 - a.t1)
        if (a.accel != 1f && p > 0f && p < 1f) p = Math.pow(p.toDouble(), a.accel.toDouble()).toFloat()
        if (p > 0f) cur = mixSt(cur, a.to, p)
    }
    return cur
}

private class Cur(
    var st: St, var bold: Int, var italic: Boolean, var underline: Boolean, var strike: Boolean, var font: FontFamily?,
    val anims: ArrayList<Anim> = ArrayList(), var kClock: Long = 0L, var kStart: Long = 0L, var kDur: Long = 0L, var kMode: Int = 0, var draw: Int = 0,
)

internal fun assKey(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

/** Font of the name: one embedded in the video first, else a guess (serif, monospace, handwriting) and otherwise the default. */
private fun fontFor(name: String, fonts: Map<String, FontFamily>): FontFamily? {
    val n = name.lowercase().trimStart('@').trim()
    if (n.isEmpty()) return null
    val k = assKey(n)
    fonts[k]?.let { return it }
    fonts.entries.firstOrNull { k.length >= 4 && (it.key.contains(k) || k.contains(it.key)) }?.let { return it.value }
    fun any(vararg w: String) = w.any { n.contains(it) }
    return when {
        any("courier", "consolas", "mono", "lucida console", "terminal") -> FontFamily.Monospace
        any("script", "hand", "brush", "comic", "cursive", "chancery", "marker") -> FontFamily.Cursive
        any("times", "georgia", "serif", "garamond", "palatino", "cambria", "minion", "bookman", "mincho", "song") && !n.contains("sans") -> FontFamily.Serif
        else -> null
    }
}

/** "&HAABBGGRR" (style) or "&HBBGGRR&" (tag) -> Color. In ASS alpha 00 is opaque. */
private fun assColor(raw: String, keepAlpha: Boolean = true): Color? {
    val t = raw.trim().removePrefix("&H").removePrefix("&h").removePrefix("H").removeSuffix("&")
    if (t.isEmpty()) return null
    val v = t.toLongOrNull(16) ?: return null
    val a = if (t.length > 6) 255 - ((v shr 24) and 0xFF).toInt() else 255
    val b = ((v shr 16) and 0xFF).toInt(); val g = ((v shr 8) and 0xFF).toInt(); val r = (v and 0xFF).toInt()
    return Color(r, g, b, if (keepAlpha) a else 255)
}

/** "&H80&" (alpha tag, 00 = opaque, FF = invisible) -> 0..1 opacity. */
private fun assAlpha(raw: String): Float? {
    val v = raw.trim().removePrefix("&H").removePrefix("&h").removePrefix("H").removeSuffix("&").toIntOrNull(16) ?: return null
    return 1f - (v and 0xFF) / 255f
}

private fun assTime(s: String): Long {
    val p = s.trim().split(':', '.')
    if (p.size < 4) return 0L
    return ((p[0].toLong() * 3600 + p[1].toLong() * 60 + p[2].toLong()) * 1000) + p[3].padEnd(3, '0').take(3).toLong()
}

private fun num(s: String) = s.trim().toFloatOrNull()

/** Legacy SSA alignment (1-3 bottom, 5-7 top, 9-11 middle) to the numpad layout (1-9). */
private fun legacyAlign(a: Int) = when (a) { in 1..3 -> a; in 5..7 -> a - 5 + 7; in 9..11 -> a - 9 + 4; else -> 2 }

/** Splits "{\b1\pos(1,2)\t(0,5,\fs30)}" into its tags, keeping parentheses together. */
private fun splitTags(b: String): List<String> {
    val out = ArrayList<String>(); val cur = StringBuilder()
    var d = 0; var started = false
    for (ch in b) {
        if (ch == '(') d++ else if (ch == ')') d = (d - 1).coerceAtLeast(0)
        if (ch == '\\' && d == 0) { if (started) out += cur.toString(); cur.setLength(0); started = true } else if (started) cur.append(ch)
    }
    if (started) out += cur.toString()
    return out
}

internal fun parseAss(text: String, fonts: Map<String, FontFamily> = emptyMap()): AssScript {
    var resX = 384f; var resY = 288f
    var hasX = false; var hasY = false
    var wrap = 0
    var legacy = false
    val styles = HashMap<String, AssStyle>()
    var section = ""
    var styleFmt = emptyList<String>(); var evFmt = emptyList<String>()
    val items = ArrayList<Pair<Int, SubItem>>()

    fun style(name: String) = styles[name] ?: styles["Default"] ?: AssStyle()
    fun yes(s: String) = s == "-1" || s == "1"

    for (rawLine in text.lineSequence()) {
        val line = rawLine.trim().removePrefix("\uFEFF")
        if (line.isEmpty() || line.startsWith(";") || line.startsWith("!:")) continue
        if (line.startsWith("[")) {
            if (section.startsWith("[script info]")) { if (hasX && !hasY) resY = resX * 3f / 4f else if (hasY && !hasX) resX = resY * 4f / 3f }
            section = line.lowercase(); legacy = legacy || section.startsWith("[v4 styles]"); continue
        }
        val key = line.substringBefore(':', "").trim().lowercase(); val value = line.substringAfter(':', "").trim()
        when {
            section.startsWith("[script info]") -> when (key) {
                "playresx" -> num(value)?.let { resX = it; hasX = true }
                "playresy" -> num(value)?.let { resY = it; hasY = true }
                "wrapstyle" -> value.toIntOrNull()?.let { wrap = it }
            }
            section.contains("styles") -> if (key == "format") styleFmt = value.split(',').map { it.trim().lowercase() } else if (key == "style") {
                val f = value.split(',', limit = styleFmt.size.coerceAtLeast(1)).map { it.trim() }
                fun g(n: String) = styleFmt.indexOf(n).let { if (it in f.indices) f[it] else "" }
                val st = AssStyle()
                num(g("fontsize"))?.let { st.fs = it }
                assColor(g("primarycolour"))?.let { st.primary = it }
                assColor(g("secondarycolour"))?.let { st.secondary = it }
                assColor(g("outlinecolour"))?.let { st.outline = it }
                (assColor(g("backcolour")) ?: assColor(g("tertiarycolour")))?.let { st.back = it }
                st.bold = g("bold").let { if (yes(it)) 1 else 0 }; st.italic = yes(g("italic"))
                st.underline = yes(g("underline")); st.strike = yes(g("strikeout"))
                g("borderstyle").toIntOrNull()?.let { st.borderStyle = it }
                num(g("outline"))?.let { st.outlineW = it }
                num(g("shadow"))?.let { st.shadow = it }
                st.font = g("fontname"); num(g("spacing"))?.let { st.spacing = it }
                num(g("scalex"))?.let { st.scx = it / 100f }; num(g("scaley"))?.let { st.scy = it / 100f }
                num(g("angle"))?.let { st.angle = it }
                g("alignment").toIntOrNull()?.let { st.align = if (legacy) legacyAlign(it) else it }
                num(g("marginl"))?.let { st.mL = it }; num(g("marginr"))?.let { st.mR = it }; num(g("marginv"))?.let { st.mV = it }
                styles[g("name").removePrefix("*")] = st
            }
            section.startsWith("[events]") -> if (key == "format") evFmt = value.split(',').map { it.trim().lowercase() } else if (key == "dialogue") {
                val f = value.split(',', limit = evFmt.size.coerceAtLeast(1))
                fun g(n: String) = evFmt.indexOf(n).let { if (it in f.indices) f[it].trim() else "" }
                val rawText = evFmt.indexOf("text").let { if (it in f.indices) f[it] else "" }
                buildItem(
                    rawText, assTime(g("start")), assTime(g("end")), style(g("style").removePrefix("*")),
                    g("marginl").toFloatOrNull() ?: 0f, g("marginr").toFloatOrNull() ?: 0f, g("marginv").toFloatOrNull() ?: 0f,
                    g("effect"), resX, resY, wrap, fonts,
                ) { styles[it.removePrefix("*")] }?.let { items += (g("layer").toIntOrNull() ?: g("marked").filter { c -> c.isDigit() }.toIntOrNull() ?: 0) to it }
            }
        }
    }
    return AssScript(items.sortedWith(compareBy({ it.first }, { it.second.start })).map { it.second })
}

/** Vector drawing commands (\p) to path operations, in script units: [0,x,y] move, [1,x,y] line, [2,x1,y1,x2,y2,x3,y3] cubic. */
private fun parseDraw(s: String, scale: Float): List<FloatArray> {
    val tk = s.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val ops = ArrayList<FloatArray>()
    var i = 0
    fun nums(): List<Float> { val r = ArrayList<Float>(); while (i < tk.size) { val v = tk[i].toFloatOrNull() ?: break; r += v * scale; i++ }; return r }
    while (i < tk.size) {
        val w = tk[i]
        if (w.toFloatOrNull() != null) { i++; continue }
        i++
        val v = nums()
        when (w.lowercase()) {
            "m", "n" -> { var k = 0; while (k + 1 < v.size) { ops += floatArrayOf(if (k == 0) 0f else 1f, v[k], v[k + 1]); k += 2 } }
            "l" -> { var k = 0; while (k + 1 < v.size) { ops += floatArrayOf(1f, v[k], v[k + 1]); k += 2 } }
            "b" -> { var k = 0; while (k + 5 < v.size) { ops += floatArrayOf(2f, v[k], v[k + 1], v[k + 2], v[k + 3], v[k + 4], v[k + 5]); k += 6 } }
            "s" -> {
                val n = v.size / 2
                for (k in 0..n - 4) {
                    fun px(j: Int) = v[(k + j) * 2]
                    fun py(j: Int) = v[(k + j) * 2 + 1]
                    if (k == 0) ops += floatArrayOf(if (ops.isEmpty()) 0f else 1f, (px(0) + 4 * px(1) + px(2)) / 6f, (py(0) + 4 * py(1) + py(2)) / 6f)
                    ops += floatArrayOf(2f, (2 * px(1) + px(2)) / 3f, (2 * py(1) + py(2)) / 3f, (px(1) + 2 * px(2)) / 3f, (py(1) + 2 * py(2)) / 3f, (px(1) + 4 * px(2) + px(3)) / 6f, (py(1) + 4 * py(2) + py(3)) / 6f)
                }
            }
            else -> Unit
        }
    }
    return ops
}

private fun buildItem(
    raw: String, start: Long, end: Long, st: AssStyle, evL: Float, evR: Float, evV: Float, effect: String,
    resX: Float, resY: Float, wrap: Int, fonts: Map<String, FontFamily>, lookup: (String) -> AssStyle?,
): SubItem? {
    val dur = (end - start).coerceAtLeast(1L)
    var align = st.align
    var px: Float? = null; var py: Float? = null
    var move: FloatArray? = null; var moveT: LongArray? = null
    var fade: FloatArray? = null
    var org: FloatArray? = null; var clip: FloatArray? = null
    var q = wrap
    val cur = Cur(baseSt(st), st.bold, st.italic, st.underline, st.strike, fontFor(st.font, fonts))
    val runs = ArrayList<Run>()
    val sb = StringBuilder()
    fun flush() {
        if (sb.isNotEmpty()) {
            runs += Run(sb.toString(), cur.bold, cur.italic, cur.underline, cur.strike, cur.font, cur.st.copy(), cur.anims.toList(), cur.kStart, cur.kDur, cur.kMode, cur.draw)
            sb.setLength(0)
        }
    }

    /** Applies one tag. Inside \t only the animatable ones count. */
    fun applyTag(t: String, c: Cur, anim: Boolean) {
        val s = c.st
        val b = baseSt(st)
        fun args(): List<String> = t.substringAfter('(', "").substringBeforeLast(')').split(',').map { it.trim() }
        fun rgb(old: Color, raw: String): Color = if (raw.isBlank()) old else (assColor(raw, false)?.copy(alpha = old.alpha) ?: old)
        fun al(old: Color, raw: String): Color = if (raw.isBlank()) old else (assAlpha(raw)?.let { old.copy(alpha = it) } ?: old)
        when {
            t.startsWith("alpha") -> t.drop(5).let { r -> s.c1 = al(s.c1, r); s.c2 = al(s.c2, r); s.c3 = al(s.c3, r); s.c4 = al(s.c4, r) }
            t.startsWith("1a") -> s.c1 = al(s.c1, t.drop(2))
            t.startsWith("2a") -> s.c2 = al(s.c2, t.drop(2))
            t.startsWith("3a") -> s.c3 = al(s.c3, t.drop(2))
            t.startsWith("4a") -> s.c4 = al(s.c4, t.drop(2))
            t.startsWith("1c") -> s.c1 = rgb(s.c1, t.drop(2))
            t.startsWith("2c") -> s.c2 = rgb(s.c2, t.drop(2))
            t.startsWith("3c") -> s.c3 = rgb(s.c3, t.drop(2))
            t.startsWith("4c") -> s.c4 = rgb(s.c4, t.drop(2))
            t.startsWith("clip(") -> if (!anim) args().let { a -> if (a.size == 4) { val v = a.map { num(it) }; if (v.all { it != null }) clip = floatArrayOf(v[0]!! / resX, v[1]!! / resY, v[2]!! / resX, v[3]!! / resY) } }
            t.startsWith("iclip(") -> Unit
            t.startsWith("c") -> s.c1 = rgb(s.c1, t.drop(1))
            t.startsWith("fscx") -> s.scx = num(t.drop(4))?.div(100f) ?: b.scx
            t.startsWith("fscy") -> s.scy = num(t.drop(4))?.div(100f) ?: b.scy
            t == "fsc" -> { s.scx = b.scx; s.scy = b.scy }
            t.startsWith("fsp") -> s.sp = num(t.drop(3)) ?: b.sp
            t.startsWith("fax") -> s.fax = num(t.drop(3)) ?: 0f
            t.startsWith("fay") -> s.fay = num(t.drop(3)) ?: 0f
            t.startsWith("frx") -> s.frx = num(t.drop(3)) ?: 0f
            t.startsWith("fry") -> s.fry = num(t.drop(3)) ?: 0f
            t.startsWith("frz") -> s.frz = num(t.drop(3)) ?: b.frz
            t.startsWith("fr") && t.drop(2).let { it.isEmpty() || num(it) != null } -> s.frz = num(t.drop(2)) ?: b.frz
            t.startsWith("fs") && !t.startsWith("fsc") -> s.fs = num(t.drop(2)) ?: b.fs
            t.startsWith("xbord") || t.startsWith("ybord") -> s.bord = num(t.drop(5)) ?: b.bord
            t.startsWith("bord") -> s.bord = num(t.drop(4)) ?: b.bord
            t.startsWith("xshad") -> s.shx = num(t.drop(5)) ?: b.shx
            t.startsWith("yshad") -> s.shy = num(t.drop(5)) ?: b.shy
            t.startsWith("shad") -> { val v = num(t.drop(4)); s.shx = v ?: b.shx; s.shy = v ?: b.shy }
            t.startsWith("blur") -> s.blur = num(t.drop(4)) ?: 0f
            t.startsWith("be") -> s.blur = num(t.drop(2)) ?: 0f
            anim -> Unit
            t.startsWith("t(") -> {
                val inner = t.substringAfter('(').substringBeforeLast(')')
                val cut = inner.indexOf('\\')
                if (cut >= 0) {
                    val head = inner.substring(0, cut).split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    var t1 = 0L; var t2 = 0L; var acc = 1f
                    when (head.size) { 1 -> acc = head[0].toFloatOrNull() ?: 1f; 2 -> { t1 = head[0].toLongOrNull() ?: 0L; t2 = head[1].toLongOrNull() ?: 0L }; else -> if (head.size >= 3) { t1 = head[0].toLongOrNull() ?: 0L; t2 = head[1].toLongOrNull() ?: 0L; acc = head[2].toFloatOrNull() ?: 1f } }
                    val target = Cur(s.copy(), c.bold, c.italic, c.underline, c.strike, c.font)
                    for (tg in splitTags(inner.substring(cut))) applyTag(tg.trim(), target, true)
                    c.anims += Anim(t1, t2, acc, target.st)
                }
            }
            t.startsWith("fad(") -> args().let { a -> if (a.size >= 2) { val i1 = a[0].toLongOrNull() ?: 0L; val o1 = a[1].toLongOrNull() ?: 0L; fade = floatArrayOf(0f, 1f, 0f, 0f, i1.toFloat(), (dur - o1).toFloat(), dur.toFloat()) } }
            t.startsWith("fade(") -> args().let { a ->
                if (a.size >= 7) {
                    fun o(i: Int) = 1f - (a[i].toFloatOrNull() ?: 0f) / 255f
                    fade = floatArrayOf(o(0), o(1), o(2), a[3].toFloatOrNull() ?: 0f, a[4].toFloatOrNull() ?: 0f, a[5].toFloatOrNull() ?: 0f, a[6].toFloatOrNull() ?: 0f)
                }
            }
            t.startsWith("pos(") -> args().let { a -> if (a.size >= 2) { px = num(a[0]); py = num(a[1]) } }
            t.startsWith("move(") -> args().let { a ->
                if (a.size >= 4) {
                    move = floatArrayOf(num(a[0]) ?: 0f, num(a[1]) ?: 0f, num(a[2]) ?: 0f, num(a[3]) ?: 0f)
                    moveT = if (a.size >= 6) longArrayOf(a[4].toLongOrNull() ?: 0L, a[5].toLongOrNull() ?: 0L) else longArrayOf(0L, dur)
                }
            }
            t.startsWith("org(") -> args().let { a -> if (a.size >= 2) { val ox = num(a[0]); val oy = num(a[1]); if (ox != null && oy != null) org = floatArrayOf(ox / resX, oy / resY) } }
            t.startsWith("an") -> t.drop(2).toIntOrNull()?.let { if (it in 1..9) align = it }
            t.startsWith("alpha") -> Unit
            t.startsWith("a") && t.drop(1).toIntOrNull() != null -> align = legacyAlign(t.drop(1).toInt())
            t.startsWith("fn") -> c.font = fontFor(t.drop(2), fonts) ?: if (t.drop(2).isBlank()) fontFor(st.font, fonts) else null
            t.startsWith("fe") -> Unit
            t.startsWith("kf") -> t.drop(2).toLongOrNull()?.let { c.kStart = c.kClock; c.kDur = it * 10; c.kClock += c.kDur; c.kMode = 2 }
            t.startsWith("ko") -> t.drop(2).toLongOrNull()?.let { c.kStart = c.kClock; c.kDur = it * 10; c.kClock += c.kDur; c.kMode = 3 }
            t.startsWith("kt") -> t.drop(2).toLongOrNull()?.let { c.kClock = it * 10 }
            t.startsWith("K") -> t.drop(1).toLongOrNull()?.let { c.kStart = c.kClock; c.kDur = it * 10; c.kClock += c.kDur; c.kMode = 2 }
            t.startsWith("k") -> t.drop(1).toLongOrNull()?.let { c.kStart = c.kClock; c.kDur = it * 10; c.kClock += c.kDur; c.kMode = 1 }
            t.startsWith("q") -> t.drop(1).toIntOrNull()?.let { q = it }
            t.startsWith("pbo") -> Unit
            t.startsWith("p") && t.drop(1).toIntOrNull() != null -> c.draw = t.drop(1).toInt().coerceAtLeast(0)
            t.startsWith("b") -> t.drop(1).toIntOrNull()?.let { c.bold = if (it == 1 || it > 1) it else 0 } ?: run { c.bold = st.bold }
            t.startsWith("i") -> t.drop(1).toIntOrNull()?.let { c.italic = it > 0 } ?: run { c.italic = st.italic }
            t.startsWith("u") -> t.drop(1).toIntOrNull()?.let { c.underline = it > 0 } ?: run { c.underline = st.underline }
            t.startsWith("s") && t.drop(1).toIntOrNull() != null -> c.strike = t.drop(1).toInt() > 0
            t.startsWith("r") -> {
                val rs = lookup(t.drop(1).trim()) ?: st
                c.st = baseSt(rs); c.bold = rs.bold; c.italic = rs.italic; c.underline = rs.underline; c.strike = rs.strike
                c.font = fontFor(rs.font, fonts); c.anims.clear()
            }
        }
    }

    var i = 0
    while (i < raw.length) {
        val ch = raw[i]
        if (ch == '{') {
            val close = raw.indexOf('}', i)
            if (close < 0) break
            flush()
            for (tag in splitTags(raw.substring(i + 1, close))) applyTag(tag.trim(), cur, false)
            i = close + 1
        } else if (ch == '<' && cur.draw == 0) {
            val close = raw.indexOf('>', i)
            if (close > i) {
                val tag = raw.substring(i + 1, close).trim().lowercase()
                when {
                    tag == "b" -> { flush(); cur.bold = 1 }
                    tag == "/b" -> { flush(); cur.bold = st.bold }
                    tag == "i" -> { flush(); cur.italic = true }
                    tag == "/i" -> { flush(); cur.italic = st.italic }
                    tag == "u" -> { flush(); cur.underline = true }
                    tag == "/u" -> { flush(); cur.underline = st.underline }
                    tag == "s" || tag == "del" || tag == "strike" -> { flush(); cur.strike = true }
                    tag == "/s" || tag == "/del" || tag == "/strike" -> { flush(); cur.strike = st.strike }
                    tag == "br" || tag == "br/" || tag == "br /" -> sb.append('\n')
                    tag.startsWith("font") || tag == "/font" -> { flush(); if (tag == "/font") { cur.st.c1 = st.primary; cur.font = fontFor(st.font, fonts) } else { parseHtmlColorAttr(tag)?.let { cur.st.c1 = it }; parseHtmlFaceAttr(tag)?.let { cur.font = fontFor(it, fonts) } } }
                    else -> sb.append(ch).also { i++; continue }
                }
                i = close + 1
            } else { sb.append(ch); i++ }
        } else if (ch == '\\' && i + 1 < raw.length && raw[i + 1] == 'N') { sb.append('\n'); i += 2 }
        else if (ch == '\\' && i + 1 < raw.length && raw[i + 1] == 'n') { sb.append(if (q == 2) '\n' else ' '); i += 2 }
        else if (ch == '\\' && i + 1 < raw.length && raw[i + 1] == 'h') { sb.append('\u00A0'); i += 2 }
        else { sb.append(ch); i++ }
    }
    flush()
    if (runs.isEmpty()) return null

    val mL = if (evL > 0f) evL else st.mL; val mR = if (evR > 0f) evR else st.mR; val mV = if (evV > 0f) evV else st.mV
    var col = (align - 1) % 3; val row = (align - 1) / 3   // col 0/1/2 = left/center/right, row 0/1/2 = bottom/middle/top
    var fixed = px != null && py != null
    var x = if (fixed) px!! / resX else when (col) { 0 -> mL / resX; 1 -> (mL + (resX - mR)) / 2f / resX; else -> 1f - mR / resX }
    var y = if (fixed) py!! / resY else when (row) { 0 -> 1f - mV / resY; 1 -> 0.5f; else -> mV / resY }
    var ax = col / 2f

    // effects: Scroll up / Scroll down / Banner
    val ef = effect.split(';').map { it.trim() }
    if (move == null && px == null) when (ef.getOrNull(0)?.lowercase()) {
        "scroll up", "scroll down" -> {
            val a = ef.getOrNull(1)?.toFloatOrNull(); val b = ef.getOrNull(2)?.toFloatOrNull(); val d = ef.getOrNull(3)?.toFloatOrNull() ?: 1f
            if (a != null && b != null) {
                val y1 = minOf(a, b); val y2 = maxOf(a, b)
                val up = ef[0].lowercase() == "scroll up"
                val total = ((y2 - y1) * d.coerceAtLeast(1f)).toLong().coerceAtLeast(1L)
                move = if (up) floatArrayOf(x * resX, y2, x * resX, y1) else floatArrayOf(x * resX, y1, x * resX, y2)
                moveT = longArrayOf(0L, total); fixed = true
            }
        }
        "banner" -> {
            val d = ef.getOrNull(1)?.toFloatOrNull() ?: 1f
            val ltr = ef.getOrNull(2) == "1"
            col = 0; ax = 0f
            move = if (ltr) floatArrayOf(-resX, y * resY, resX, y * resY) else floatArrayOf(resX, y * resY, -resX, y * resY)
            moveT = longArrayOf(0L, (2f * resX * d.coerceAtLeast(1f)).toLong().coerceAtLeast(1L)); fixed = true
        }
    }

    val box = if (st.borderStyle == 3) st.back else null
    val frozen = runs.toList()
    val first = frozen[0]
    val baseFs = if (st.fs > 0f) st.fs else 20f
    val animated = frozen.any { it.anims.isNotEmpty() || it.kMode > 0 }
    val defRes = resY
    fun dynAt(t: Long): ItemDyn {
        val s = first.at(t, dur)
        return ItemDyn(
            outline = if (box != null) 0f else s.bord.coerceAtLeast(0f) / defRes, outlineColor = s.c3,
            shx = s.shx / defRes, shy = s.shy / defRes, shadowColor = if (box != null) Color.Transparent else s.c4,
            rx = s.frx, ry = s.fry, rz = s.frz, blur = s.blur.coerceAtLeast(0f) / defRes,
        )
    }
    val staticDyn = if (animated || first.anims.isNotEmpty()) null else dynAt(0L)

    // vector drawing: every run is a \p drawing
    var shape: DrawShape? = null
    if (frozen.all { it.draw > 0 }) {
        val ops = ArrayList<FloatArray>()
        for (r in frozen) ops += parseDraw(r.text, 1f / (1 shl (r.draw - 1)).toFloat())
        var minX = Float.MAX_VALUE; var minY = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        for (o in ops) { var k = 1; while (k + 1 < o.size) { minX = minOf(minX, o[k]); maxX = maxOf(maxX, o[k]); minY = minOf(minY, o[k + 1]); maxY = maxOf(maxY, o[k + 1]); k += 2 } }
        if (ops.isEmpty() || maxX <= minX && maxY <= minY) return null
        val norm = ops.map { o -> FloatArray(o.size) { k -> if (k == 0) o[0] else if (k % 2 == 1) (o[k] - minX) / resY else (o[k] - minY) / resY } }
        shape = DrawShape(norm, (maxX - minX) / resY, (maxY - minY) / resY)
    } else if (frozen.any { it.draw > 0 }) {
        // a drawing mixed with text: show only the text
    }
    val textRuns = frozen.filter { it.draw == 0 }
    if (shape == null && textRuns.all { it.text.isBlank() }) return null

    return SubItem(
        build = { px2, density, mode, t ->
            buildAnnotatedString {
                for (r in textRuns) {
                    val s = r.at(t, dur)
                    val start0 = length
                    append(decodeHtmlEntities(r.text))
                    val kc = r.kMode > 0 && t < r.kStart + (if (r.kMode == 2) r.kDur / 2 else 0L)
                    val c = when (mode) { 0 -> if (kc) s.c2 else s.c1; 1 -> s.c3; else -> s.c4 }
                    val f = (s.fs / baseFs) * s.scy
                    addStyle(
                        SpanStyle(
                            fontWeight = when { r.bold <= 0 -> FontWeight.Normal; r.bold == 1 -> FontWeight.Bold; else -> FontWeight(r.bold.coerceIn(1, 1000)) },
                            fontStyle = if (r.italic) FontStyle.Italic else FontStyle.Normal,
                            fontFamily = r.font,
                            textDecoration = when { r.underline && r.strike -> TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough)); r.underline -> TextDecoration.Underline; r.strike -> TextDecoration.LineThrough; else -> null },
                            color = c,
                            fontSize = with(density) { (px2 * f).toSp() },
                            letterSpacing = if (s.sp != 0f) with(density) { (px2 * s.sp / baseFs).toSp() } else androidx.compose.ui.unit.TextUnit.Unspecified,
                            textGeometricTransform = if (s.scx != s.scy || s.fax != 0f) TextGeometricTransform(scaleX = if (s.scy != 0f) s.scx / s.scy else 1f, skewX = -s.fax) else null,
                        ),
                        start0, length,
                    )
                }
            }
        },
        x = x, y = y, ax = ax, ay = when (row) { 0 -> 1f; 1 -> 0.5f; else -> 0f },
        size = baseFs / resY,
        align = when (col) { 0 -> TextAlign.Start; 1 -> TextAlign.Center; else -> TextAlign.End },
        maxW = if (fixed && q != 2) 0.95f else if (q == 2) 1f else ((resX - mL - mR) / resX).coerceIn(0.2f, 1f),
        fill = first.st.c1, dyn = { t -> staticDyn ?: dynAt(t) }, box = box,
        start = start, end = end, fade = fade,
        move = move?.let { floatArrayOf(it[0] / resX, it[1] / resY, it[2] / resX, it[3] / resY) }, moveT = moveT,
        fixed = fixed, bottomUp = row != 2,
        animated = animated || first.anims.isNotEmpty(), clip = clip, org = org, drawing = shape,
    )
}
