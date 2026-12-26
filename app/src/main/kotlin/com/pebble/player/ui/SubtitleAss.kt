package com.pebble.player.ui

import android.graphics.Typeface
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.text.Cue
import kotlinx.coroutines.delay

internal fun isAssName(n: String) = n.endsWith(".ass", true) || n.endsWith(".ssa", true)

/** Look of a line at one moment (all sizes are fractions of the picture height). */
internal class ItemDyn(
    val outline: Float, val outlineColor: Color, val shx: Float, val shy: Float, val shadowColor: Color,
    val rx: Float = 0f, val ry: Float = 0f, val rz: Float = 0f, val blur: Float = 0f,
)

/** A \p vector drawing: path operations ([0,x,y] move, [1,x,y] line, [2,x1,y1,x2,y2,x3,y3] cubic) already divided by the picture height. */
internal class DrawShape(val ops: List<FloatArray>, val w: Float, val h: Float)

/** One subtitle line with everything the file says about how it looks and where it goes (all positions are fractions of the picture). */
internal class SubItem(
    /** mode 0 = fill, 1 = outline, 2 = shadow; t = ms since the line started (only matters when [animated]). */
    val build: (px: Float, density: Density, mode: Int, t: Long) -> AnnotatedString,
    val x: Float, val y: Float, val ax: Float, val ay: Float,
    val size: Float,
    val align: TextAlign, val maxW: Float,
    val fill: Color, val dyn: (Long) -> ItemDyn, val box: Color?,
    val start: Long = 0L, val end: Long = Long.MAX_VALUE,
    val fade: FloatArray? = null,    // [alpha1, alpha2, alpha3, t1, t2, t3, t4]
    val move: FloatArray? = null, val moveT: LongArray? = null,
    val fixed: Boolean = false,      // placed with \pos: never pushed away by other lines
    val bottomUp: Boolean = true,    // when two lines overlap, push up (bottom/middle) or down (top)
    val animated: Boolean = false,   // \t animations or karaoke: redrawn every frame
    val clip: FloatArray? = null, val org: FloatArray? = null,
    val drawing: DrawShape? = null,
)

/** Turns a styled subtitle line (colors, bold, italic, underline...) into Compose text. */
private fun styled(cs: CharSequence, colors: Boolean): AnnotatedString = buildAnnotatedString {
    append(cs.toString())
    if (cs is Spanned) for (sp in cs.getSpans(0, cs.length, Any::class.java)) {
        val s = cs.getSpanStart(sp); val e = cs.getSpanEnd(sp)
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
        if (st != null) addStyle(st, s, e)
    }
}

internal fun decodeSubtitleBytes(bytes: ByteArray): String {
    if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
        return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    }
    if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
        return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    }
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes))
            .toString()
    } catch (_: Exception) {
        String(bytes, java.nio.charset.Charset.forName("windows-1252"))
    }
}

private val cueDyn = ItemDyn(0.004f, Color.Black, 0f, 0f, Color(0x99000000), blur = 0.003f)

internal fun cueItems(cues: List<Cue>): List<SubItem> = cues.mapNotNull { c ->
    val raw = c.text ?: return@mapNotNull null
    val rich = parseRichCue(raw, keepColors = true)
    if (rich.plainText.isBlank()) return@mapNotNull null
    val plain = parseRichCue(raw, keepColors = false).annotated
    val an = rich.align
    val col = an?.let { (it - 1) % 3 }
    val row = an?.let { (it - 1) / 3 }
    val hasPos = rich.posX != null && rich.posY != null
    val ln = when {
        hasPos -> (rich.posY!! / 100f).coerceIn(0.02f, 0.98f)
        row == 2 -> 0.08f
        row == 1 -> 0.5f
        row == 0 -> 0.93f
        c.line != Cue.DIMEN_UNSET && c.lineType == Cue.LINE_TYPE_FRACTION -> c.line
        else -> 0.93f
    }
    val x = when {
        hasPos -> (rich.posX!! / 100f).coerceIn(0.02f, 0.98f)
        col == 0 -> 0.06f
        col == 2 -> 0.94f
        c.position != Cue.DIMEN_UNSET -> c.position
        else -> 0.5f
    }
    val ax = when {
        col == 0 -> 0f
        col == 2 -> 1f
        c.positionAnchor == Cue.ANCHOR_TYPE_START -> 0f
        c.positionAnchor == Cue.ANCHOR_TYPE_END -> 1f
        else -> 0.5f
    }
    val ay = when {
        row == 2 -> 0f
        row == 1 -> 0.5f
        row == 0 -> 1f
        c.lineAnchor == Cue.ANCHOR_TYPE_START -> 0f
        c.lineAnchor == Cue.ANCHOR_TYPE_MIDDLE -> 0.5f
        else -> 1f
    }
    val textAlign = when {
        col == 0 -> TextAlign.Start
        col == 2 -> TextAlign.End
        c.textAlignment?.name == "ALIGN_NORMAL" -> TextAlign.Start
        c.textAlignment?.name == "ALIGN_OPPOSITE" -> TextAlign.End
        else -> TextAlign.Center
    }
    SubItem(
        build = { _, _, mode, _ -> if (mode == 0) rich.annotated else plain },
        x = x, y = ln, ax = ax, ay = ay,
        size = if ((c.textSizeType == Cue.TEXT_SIZE_TYPE_FRACTIONAL || c.textSizeType == Cue.TEXT_SIZE_TYPE_FRACTIONAL_IGNORE_PADDING) && c.textSize > 0f) c.textSize else 0.05f,
        align = textAlign,
        maxW = if (c.size != Cue.DIMEN_UNSET && c.size > 0f) c.size else 0.92f,
        fill = Color.White, dyn = { cueDyn }, box = null,
        fade = rich.fade,
        fixed = hasPos,
        bottomUp = ln > 0.4f,
    )
}

private fun fadeAlpha(i: SubItem, t: Long): Float {
    val f = i.fade ?: return 1f
    val tt = t.toFloat()
    return when {
        tt < f[3] -> f[0]
        tt < f[4] -> f[0] + (f[1] - f[0]) * (tt - f[3]) / (f[4] - f[3]).coerceAtLeast(1f)
        tt < f[5] -> f[1]
        tt < f[6] -> f[1] + (f[2] - f[1]) * (tt - f[5]) / (f[6] - f[5]).coerceAtLeast(1f)
        else -> f[2]
    }.coerceIn(0f, 1f)
}

@Composable
private fun SubText(i: SubItem, h: Float, density: Density, time: LongState) {
    val px = i.size * h
    val t = if (i.animated) time.longValue - i.start else 0L
    val d = i.dyn(t)
    val shape = i.drawing
    Box(
        Modifier.graphicsLayer { alpha = if (i.fade != null) fadeAlpha(i, time.longValue - i.start) else 1f }
            .then(if (i.box != null) Modifier.background(i.box) else Modifier),
    ) {
        if (shape != null) {
            androidx.compose.foundation.Canvas(Modifier.size(with(density) { (shape.w * h).toDp() }, with(density) { (shape.h * h).toDp() })) {
                val p = androidx.compose.ui.graphics.Path()
                for (o in shape.ops) when (o[0].toInt()) {
                    0 -> p.moveTo(o[1] * h, o[2] * h)
                    1 -> p.lineTo(o[1] * h, o[2] * h)
                    else -> p.cubicTo(o[1] * h, o[2] * h, o[3] * h, o[4] * h, o[5] * h, o[6] * h)
                }
                drawPath(p, i.fill)
                if (d.outline > 0f) drawPath(p, d.outlineColor, style = Stroke(width = d.outline * h * 2f, join = StrokeJoin.Round))
            }
            return@Box
        }
        val sp = with(density) { px.toSp() }
        val blurPx = (d.blur * h).coerceAtLeast(0f)
        val style = TextStyle(fontSize = sp, lineHeight = sp * 1.15f, textAlign = i.align)
        if ((d.shx != 0f || d.shy != 0f) && d.shadowColor.alpha > 0f && i.box == null) {
            val dx = (d.shx * h).toInt(); val dy = (d.shy * h).toInt()
            val shStyle = if (blurPx > 0.5f) {
                style.copy(color = d.shadowColor, shadow = androidx.compose.ui.graphics.Shadow(d.shadowColor, blurRadius = blurPx * 2f))
            } else {
                style.copy(color = d.shadowColor)
            }
            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(dx, dy) }) {
                if (d.outline > 0f) Text(i.build(px, density, 2, t), style = shStyle.copy(drawStyle = Stroke(width = d.outline * h * 2f, join = StrokeJoin.Round)))
                Text(i.build(px, density, 2, t), style = shStyle)
            }
        }
        val outlineShadow = if (blurPx > 0.5f && d.outline > 0f && i.box == null) {
            androidx.compose.ui.graphics.Shadow(d.outlineColor.copy(alpha = d.outlineColor.alpha * 0.85f), blurRadius = blurPx * 2.5f)
        } else null
        if (d.outline > 0f) Text(i.build(px, density, 1, t), style = style.copy(color = d.outlineColor, drawStyle = Stroke(width = d.outline * h * 2f, join = StrokeJoin.Round), shadow = outlineShadow))
        val fillShadow = if (blurPx > 0.5f && d.outline <= 0f && i.box == null) {
            androidx.compose.ui.graphics.Shadow(d.outlineColor.copy(alpha = 0.75f), blurRadius = blurPx * 2.5f)
        } else null
        Text(i.build(px, density, 0, t), style = style.copy(color = i.fill, shadow = fillShadow))
    }
}

/**
 * Draws subtitle lines over the picture, where the file wants them: its colors, sizes, outline, alignment, \pos / \move, fades,
 * and lines that would overlap are stacked instead of printed on top of each other.
 */
@Composable
internal fun SubLayer(
    items: List<SubItem>,
    vSize: VideoSize,
    time: LongState,
    modifier: Modifier = Modifier,
    bottomLift: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val density = LocalDensity.current
    val liftPx = with(density) { bottomLift.toPx() }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val boxW = constraints.maxWidth.toFloat(); val boxH = constraints.maxHeight.toFloat()
        // the area the picture covers (letterboxed), so positions line up with the video
        val vw = vSize.width * (if (vSize.pixelWidthHeightRatio > 0f) vSize.pixelWidthHeightRatio else 1f); val vh = vSize.height.toFloat()
        val k = if (vw > 0f && vh > 0f) minOf(boxW / vw, boxH / vh) else 1f
        val w = if (vw > 0f) vw * k else boxW; val h = if (vh > 0f) vh * k else boxH
        Layout(
            content = { items.forEach { key(it) { SubText(it, h, density, time) } } },
            modifier = Modifier.align(Alignment.Center).size(with(density) { w.toDp() }, with(density) { h.toDp() }),
        ) { ms, c ->
            val ww = c.maxWidth; val hh = c.maxHeight
            val ps = ms.mapIndexed { n, m -> m.measure(Constraints(maxWidth = (ww * items[n].maxW).toInt().coerceAtLeast(1))) }
            layout(ww, hh) {
                val flow = ArrayList<IntArray>() // left, top, right, bottom of lines already placed in the normal flow
                items.forEachIndexed { n, it ->
                    val p = ps[n]
                    var fx = it.x; var fy = it.y
                    if (it.move != null && it.moveT != null) {
                        val t = time.longValue - it.start
                        val t1 = it.moveT[0]; val t2 = it.moveT[1]
                        val f = if (t2 <= t1) 1f else ((t - t1).toFloat() / (t2 - t1)).coerceIn(0f, 1f)
                        fx = it.move[0] + (it.move[2] - it.move[0]) * f; fy = it.move[1] + (it.move[3] - it.move[1]) * f
                    }
                    var x = (fx * ww - it.ax * p.width).toInt()
                    var y = (fy * hh - it.ay * p.height).toInt()
                    if (!it.fixed && it.move == null && it.bottomUp && liftPx > 0f) {
                        val boxBottomInScreen = (boxH + hh) / 2f
                        val gapBelowPic = (boxH - boxBottomInScreen).coerceAtLeast(0f)
                        val picLift = (liftPx - gapBelowPic).coerceAtLeast(0f)
                        y -= picLift.toInt()
                    }
                    if (!it.fixed && it.move == null) {
                        var guard = 0
                        while (guard++ < 12) {
                            val hit = flow.firstOrNull { r -> x < r[2] && x + p.width > r[0] && y < r[3] && y + p.height > r[1] } ?: break
                            y = if (it.bottomUp) hit[1] - p.height else hit[3]
                        }
                    }
                    x = x.coerceIn(0, (ww - p.width).coerceAtLeast(0)); y = y.coerceIn(0, (hh - p.height).coerceAtLeast(0))
                    if (!it.fixed) flow += intArrayOf(x, y, x + p.width, y + p.height)
                    val clipR = it.clip?.let { c -> floatArrayOf(c[0] * ww - x, c[1] * hh - y, c[2] * ww - x, c[3] * hh - y) }
                    val d = it.dyn(if (it.animated) time.longValue - it.start else 0L)
                    val orgX = it.org?.let { o -> (o[0] * ww - x) / p.width.coerceAtLeast(1) }
                    val orgY = it.org?.let { o -> (o[1] * hh - y) / p.height.coerceAtLeast(1) }
                    if (d.rx == 0f && d.ry == 0f && d.rz == 0f && clipR == null) p.place(x, y) else p.placeWithLayer(x, y) {
                        rotationZ = -d.rz; rotationX = d.rx; rotationY = -d.ry; cameraDistance = 16f * density.density
                        if (orgX != null && orgY != null) transformOrigin = androidx.compose.ui.graphics.TransformOrigin(orgX, orgY)
                        if (clipR != null) {
                            clip = true
                            this.shape = object : androidx.compose.ui.graphics.Shape {
                                override fun createOutline(size: androidx.compose.ui.geometry.Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: Density) =
                                    androidx.compose.ui.graphics.Outline.Rectangle(androidx.compose.ui.geometry.Rect(clipR[0], clipR[1], clipR[2], clipR[3]))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A loaded .ass / .ssa file played in sync with the video. */
@Composable
internal fun AssFile(
    script: AssScript,
    player: Player,
    vSize: VideoSize,
    modifier: Modifier = Modifier,
    bottomLift: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val time = remember { mutableLongStateOf(0L) }
    var active by remember { mutableStateOf<List<SubItem>>(emptyList()) }
    LaunchedEffect(script, player) {
        while (true) {
            val t = player.currentPosition
            time.longValue = t
            val now = script.items.filter { t >= it.start && t < it.end }
            if (now != active) active = now // same line objects = same list: nothing to redraw
            if (player.isPlaying) withFrameNanos { } else delay(80)
        }
    }
    SubLayer(active, vSize, time, modifier, bottomLift = bottomLift)
}
