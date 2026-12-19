package com.pebble.player.ui

import android.content.Context
import android.net.Uri
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** Reads positions and sizes straight out of the file (a small window, so a big video is not loaded into memory). */
private class Rd(val ch: FileChannel) {
    val size = ch.size()
    var pos = 0L
    private val buf = ByteBuffer.allocate(8192)
    private var bs = 0L
    private var bl = 0

    fun u8(): Int {
        if (pos >= size) return -1
        if (pos < bs || pos >= bs + bl) {
            buf.clear()
            val n = ch.read(buf, pos)
            if (n <= 0) return -1
            bs = pos; bl = n
        }
        return buf.get((pos++ - bs).toInt()).toInt() and 0xFF
    }

    /** Element id (marker bits kept), or -1. */
    fun id(): Long {
        val b = u8(); if (b <= 0) return -1
        val len = Integer.numberOfLeadingZeros(b) - 24 + 1
        if (len > 4) return -1
        var v = b.toLong()
        repeat(len - 1) { v = (v shl 8) or u8().toLong().and(0xFF) }
        return v
    }

    /** Element size or track number: -1 = unknown size, -2 = broken file. */
    fun vint(): Long {
        val b = u8(); if (b <= 0) return -2
        val len = Integer.numberOfLeadingZeros(b) - 24 + 1
        if (len > 8) return -2
        var v = (b and (0xFF shr len)).toLong()
        var ones = v == (1L shl (8 - len)) - 1
        repeat(len - 1) { val c = u8(); if (c != 0xFF) ones = false; v = (v shl 8) or c.toLong().and(0xFF) }
        return if (ones) -1L else v
    }

    fun uint(n: Int): Long { var v = 0L; repeat(n.coerceIn(0, 8)) { v = (v shl 8) or u8().toLong().and(0xFF) }; return v }

    fun bytes(n: Int): ByteArray {
        val a = ByteArray(n.coerceAtLeast(0))
        val bb = ByteBuffer.wrap(a)
        var p = pos
        while (bb.hasRemaining()) { val k = ch.read(bb, p); if (k <= 0) break; p += k }
        pos += a.size
        return a
    }
}

private const val SEGMENT = 0x18538067L
private const val INFO = 0x1549A966L
private const val TSCALE = 0x2AD7B1L
private const val TRACKS = 0x1654AE6BL
private const val TENTRY = 0xAEL
private const val TNUM = 0xD7L
private const val TTYPE = 0x83L
private const val TCODEC = 0x86L
private const val TPRIV = 0x63A2L
private const val CLUSTER = 0x1F43B675L
private const val CTIME = 0xE7L
private const val SBLOCK = 0xA3L
private const val BGROUP = 0xA0L
private const val BLOCK = 0xA1L
private const val BDUR = 0x9BL
private const val ATTACH = 0x1941A469L
private const val AFILE = 0x61A7L
private const val AFNAME = 0x466EL
private const val AFDATA = 0x465CL
private val TOP = setOf(CLUSTER, 0x1C53BB6BL, 0x1254C367L, 0x1043A770L, ATTACH, TRACKS, INFO, 0x114D9B74L)

private class Line(val start: Long, val dur: Long, val payload: ByteArray)

private fun stamp(ms: Long): String {
    val t = ms.coerceAtLeast(0L)
    return "%d:%02d:%02d.%02d".format(t / 3600000, t / 60000 % 60, t / 1000 % 60, t % 1000 / 10)
}

/**
 * Pulls the .ass / .ssa subtitle tracks (and the fonts attached to the video) out of an MKV file and parses them with their
 * complete styling, so embedded subtitles get the same full support as a loaded .ass file. One script per track, in track order.
 * Returns an empty list for any other kind of file.
 */
internal fun readMkvAss(ctx: Context, uri: Uri, alive: () -> Boolean = { true }): List<AssScript> {
    val pfd = try { ctx.contentResolver.openFileDescriptor(uri, "r") } catch (_: Exception) { null } ?: return emptyList()
    return try {
        pfd.use {
            val r = Rd(FileInputStream(it.fileDescriptor).channel)
            if (r.id() != 0x1A45DFA3L) return@use emptyList()
            val hs = r.vint(); if (hs < 0) return@use emptyList()
            r.pos += hs
            if (r.id() != SEGMENT) return@use emptyList()
            val ss = r.vint()
            val segEnd = if (ss < 0) r.size else minOf(r.size, r.pos + ss)

            var scale = 1_000_000L
            val order = ArrayList<Int>()
            val privs = HashMap<Int, String>()
            val lines = HashMap<Int, ArrayList<Line>>()
            val fontFiles = ArrayList<Pair<String, ByteArray>>()
            var tracksDone = false

            fun children(from: Long, to: Long, each: (Long, Long) -> Unit) {
                r.pos = from
                while (r.pos < to) {
                    val id = r.id(); val s = r.vint()
                    if (id < 0 || s < 0) break
                    val ds = r.pos
                    each(id, s)
                    r.pos = ds + s
                }
            }

            fun block(ds: Long, s: Long, ct: Long, dur: Long) {
                r.pos = ds
                val tn = r.vint().toInt()
                val tc = ((r.u8() shl 8) or r.u8()).toShort().toLong()
                val flags = r.u8()
                if (tn !in order || flags and 0x06 != 0) return
                val n = (ds + s - r.pos).toInt()
                if (n <= 0 || n > 1_000_000) return
                lines.getOrPut(tn) { ArrayList() } += Line((ct + tc) * scale / 1_000_000L, if (dur >= 0) dur * scale / 1_000_000L else 4000L, r.bytes(n))
            }

            r.pos = r.pos.coerceAtLeast(0L)
            while (r.pos < segEnd && alive()) {
                val id = r.id(); val s = r.vint()
                if (id < 0 || s == -2L) break
                val ds = r.pos
                when (id) {
                    INFO -> children(ds, ds + s) { cid, cs -> if (cid == TSCALE) scale = r.uint(cs.toInt()) }
                    TRACKS -> {
                        children(ds, ds + s) { cid, cs ->
                            if (cid == TENTRY) {
                                var num = -1; var type = -1L; var codec = ""; var priv = ""
                                children(r.pos, r.pos + cs) { eid, es ->
                                    when (eid) {
                                        TNUM -> num = r.uint(es.toInt()).toInt()
                                        TTYPE -> type = r.uint(es.toInt())
                                        TCODEC -> codec = String(r.bytes(es.toInt()), Charsets.UTF_8)
                                        TPRIV -> { if (es < 2_000_000) priv = String(r.bytes(es.toInt()), Charsets.UTF_8) }
                                        else -> Unit
                                    }
                                }
                                if (type == 17L && num >= 0 && (codec.startsWith("S_TEXT/ASS") || codec.startsWith("S_TEXT/SSA") || codec == "S_ASS" || codec == "S_SSA")) { order += num; privs[num] = priv }
                            }
                        }
                        tracksDone = true
                        if (order.isEmpty()) return@use emptyList()
                    }
                    ATTACH -> children(ds, ds + s) { cid, cs ->
                        if (cid == AFILE) {
                            var name = ""; var data: ByteArray? = null
                            children(r.pos, r.pos + cs) { fid, fs ->
                                when (fid) {
                                    AFNAME -> name = String(r.bytes(fs.toInt()), Charsets.UTF_8)
                                    AFDATA -> { if (fs in 1..25_000_000L) data = r.bytes(fs.toInt()) }
                                    else -> Unit
                                }
                            }
                            val d = data
                            if (d != null && (name.endsWith(".ttf", true) || name.endsWith(".otf", true) || name.endsWith(".ttc", true))) fontFiles += name to d
                        }
                    }
                    CLUSTER -> {
                        if (!tracksDone) return@use emptyList()
                        val end = if (s >= 0) ds + s else Long.MAX_VALUE
                        var ct = 0L
                        r.pos = ds
                        while (r.pos < end && r.pos < r.size) {
                            val p0 = r.pos
                            val cid = r.id(); val cs = r.vint()
                            if (cid < 0 || cs == -2L) { r.pos = r.size; break }
                            if (s < 0 && cid in TOP) { r.pos = p0; break }
                            val cds = r.pos
                            when (cid) {
                                CTIME -> ct = r.uint(cs.toInt())
                                SBLOCK -> block(cds, cs, ct, -1L)
                                BGROUP -> {
                                    var bpos = -1L; var bsize = 0L; var dur = -1L
                                    children(cds, cds + cs) { gid, gs -> if (gid == BLOCK) { bpos = r.pos; bsize = gs } else if (gid == BDUR) { dur = r.uint(gs.toInt()) } }
                                    if (bpos >= 0) block(bpos, bsize, ct, dur)
                                }
                            }
                            if (cs < 0) break
                            r.pos = cds + cs
                        }
                        if (s >= 0) r.pos = ds + s
                        continue
                    }
                }
                if (s >= 0) r.pos = ds + s else break
            }
            if (order.isEmpty()) return@use emptyList()

            // fonts that travel inside the video
            val fonts = HashMap<String, FontFamily>()
            val dir = File(ctx.cacheDir, "mkvfonts").apply { mkdirs() }
            for ((name, data) in fontFiles) {
                runCatching {
                    val f = File(dir, name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_"))
                    if (!f.exists() || f.length() != data.size.toLong()) f.writeBytes(data)
                    if (android.graphics.Typeface.Builder(f).build() != null) fonts[assKey(name.substringBeforeLast('.'))] = FontFamily(Font(f))
                }
            }

            order.mapNotNull { tn ->
                val head = (privs[tn] ?: "").replace("\r", "").substringBefore("[Events]").trimEnd() + "\n\n"
                val sb = StringBuilder(head)
                sb.append("[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n")
                for (l in lines[tn].orEmpty()) {
                    val f = String(l.payload, Charsets.UTF_8).trimEnd('\r', '\n').split(',', limit = 9)
                    if (f.size < 9) continue
                    sb.append("Dialogue: ").append(f[1].trim()).append(',').append(stamp(l.start)).append(',').append(stamp(l.start + l.dur)).append(',')
                        .append(f[2]).append(',').append(f[3]).append(',').append(f[4]).append(',').append(f[5]).append(',').append(f[6]).append(',').append(f[7]).append(',').append(f[8]).append('\n')
                }
                runCatching { parseAss(sb.toString(), fonts) }.getOrNull()
            }
        }
    } catch (_: Throwable) { emptyList() }
}
