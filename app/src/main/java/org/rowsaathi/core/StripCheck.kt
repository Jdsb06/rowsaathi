package org.rowsaathi.core

import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin

/**
 * Isolated reread. The strip is derived ONLY from train-ID evidence: it is centred on the requested
 * train ID, its height comes from that ID's height and the distance to neighbouring IDs, and it is
 * deskewed by the header baseline angle. The candidate platform box is used solely to CHECK that it
 * fits inside — never to move, rotate or grow the strip. The strip is then recognised again on its own
 * and must reproduce exactly the same train, platform and time, with no extra cells.
 *
 * The same recogniser reads both images, so errors can be correlated. This is a context-sensitivity
 * check (does the answer survive removing neighbouring rows?), not an independent oracle.
 */
class StripCheck(
    private val heightFactor: Float = 1.00f,
    private val gapFactor: Float = 0.45f,
    /** How far the far (PF) end may poke out of the band, as a fraction of glyph height. The strip is
     *  only a veto, so a clipped PF glyph can only make the reread fail, never change the answer. */
    private val pfOverflow: Float = 0.20f,
    private val marginPx: Float = 2f,
    /** Upscale the strip so a train digit is ≈ this many pixels tall (ML Kit wants ~16 px+ per glyph). */
    private val targetGlyphPx: Float = 40f,
    private val maxScale: Float = 3f,
) {
    /**
     * Mapping between full-frame pixels and strip-image pixels:
     * strip = scale · (R(−angle, pivot)·p − (0, top)) + (0, pad)
     */
    data class Strip(
        val top: Float, val bottom: Float, val width: Int,
        val angleRad: Float, val pivotX: Float, val pivotY: Float,
        val scale: Float, val pad: Float,
    ) {
        val outWidth: Int get() = kotlin.math.ceil(width * scale).toInt()
        val outHeight: Int get() = kotlin.math.ceil((bottom - top) * scale + 2 * pad).toInt()

        /** Full frame → deskewed frame (before cropping). */
        fun deskew(x: Float, y: Float): Pair<Float, Float> = rot(x, y, -angleRad)

        /** Full frame → strip image (used by tests and the overlay). */
        fun toStrip(b: Box): Box {
            val pts = listOf(b.left to b.top, b.right to b.top, b.left to b.bottom, b.right to b.bottom).map { (x, y) ->
                val (dx, dy) = deskew(x, y); (dx * scale) to ((dy - top) * scale + pad)
            }
            return Box(pts.minOf { it.first }, pts.minOf { it.second }, pts.maxOf { it.first }, pts.maxOf { it.second })
        }

        fun fromStrip(b: Box): Box {
            val pts = listOf(b.left to b.top, b.right to b.top, b.left to b.bottom, b.right to b.bottom).map { (x, y) ->
                rot(x / scale, (y - pad) / scale + top, angleRad)
            }
            return Box(pts.minOf { it.first }, pts.minOf { it.second }, pts.maxOf { it.first }, pts.maxOf { it.second })
        }

        private fun rot(x: Float, y: Float, a: Float): Pair<Float, Float> {
            val c = cos(a); val s = sin(a); val dx = x - pivotX; val dy = y - pivotY
            return (pivotX + dx * c - dy * s) to (pivotY + dx * s + dy * c)
        }
    }

    /** Why the last plan() returned null (diagnostics only; never used for decisions). */
    var lastPlanWhy: String = ""
        private set

    fun plan(c: Candidate, frameWidth: Int, frameHeight: Int): Strip? {
        // Tightly packed LED boards (gap ≈ 1.1× glyph height): the band may reach up to the
        // neighbour's box edge, never past it; the intrusion check below still guards that (ADR-015).
        val h = c.trainBox.height
        val halfH = minOf(heightFactor * h, maxOf(gapFactor * c.rowGap, c.rowGap - 0.5f * h - marginPx))
        val px = c.trainBox.centerX; val py = c.trainBox.centerY
        val angle = atan(c.layout.slope)
        val probe = Strip(py - halfH, py + halfH, frameWidth, angle, px, py, 1f, 0f)
        if (probe.top < 0 || probe.bottom > frameHeight) { lastPlanWhy = "band off frame"; return null }
        fun deskewed(b: Box): Box {
            val p = listOf(probe.deskew(b.left, b.top), probe.deskew(b.right, b.top), probe.deskew(b.left, b.bottom), probe.deskew(b.right, b.bottom))
            return Box(p.minOf { it.first }, p.minOf { it.second }, p.maxOf { it.first }, p.maxOf { it.second })
        }
        val band = Box(0f, probe.top, frameWidth.toFloat(), probe.bottom)
        // Both ends of the row must fit inside the ID-derived band…
        val dt = deskewed(c.trainBox); val dp = deskewed(c.pfBox)
        if (!band.contains(dt.inset(-marginPx)) || !band.contains(dp.inset(pfOverflow * h - marginPx))) {
            lastPlanWhy = "end outside band: band=${band.top.toInt()}..${band.bottom.toInt()} id=${dt.top.toInt()}..${dt.bottom.toInt()} pf=${dp.top.toInt()}..${dp.bottom.toInt()} idH=${c.trainBox.height.toInt()} gap=${c.rowGap.toInt()} slope=${"%.3f".format(c.layout.slope)}"
            return null
        }
        // …and no other row's ID may intrude.
        if (c.anchors.any { it != c.trainBox && deskewed(it).intersects(band) }) { lastPlanWhy = "neighbour intrudes"; return null }
        val scale = (targetGlyphPx / c.trainBox.height).coerceIn(1f, maxScale)
        return probe.copy(scale = scale, pad = 0.5f * c.trainBox.height * scale)
    }

    /** [stripFrame] is the OCR of the strip image, in strip-image coordinates. */
    fun verify(c: Candidate, strip: Strip, stripFrame: OcrFrame): Reject? {
        val tokens = TokenSplit.splitAll(stripFrame.tokens.map { tk -> tk.copy(box = strip.fromStrip(tk.box), chars = tk.chars?.map { strip.fromStrip(it) }) })
        val l = c.layout
        val ids = tokens.filter { l.inTrain(it.box) }
        val pfs = tokens.filter { l.inPf(it.box) }
        val times = tokens.filter { l.inTime(it.box) }
        if (ids.size != 1 || ids[0].text != c.train) return Reject.STRIP_MISMATCH
        if (pfs.size != 1 || !PairMatcher.PLATFORM.matches(pfs[0].text) || PairMatcher.platformValue(pfs[0].text) != c.pf) return Reject.STRIP_MISMATCH
        if (times.size != 1 || times[0].text != c.time) return Reject.STRIP_MISMATCH
        // The reread cell must be the same physical cell, not a different one that happens to match.
        if (abs(pfs[0].box.centerX - c.pfBox.centerX) > c.pfBox.width + c.rowHeight) return Reject.STRIP_MISMATCH
        if (abs(pfs[0].box.centerY - c.pfBox.centerY) > c.rowHeight) return Reject.STRIP_MISMATCH
        return null
    }
}

fun Box.inset(d: Float) = Box(left + d, top + d, right - d, bottom - d)
