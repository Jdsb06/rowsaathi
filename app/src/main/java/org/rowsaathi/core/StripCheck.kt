package org.rowsaathi.core

import kotlin.math.abs

/**
 * Isolated reread. The strip's vertical extent is derived ONLY from train-ID boxes (the target's height
 * and its distance to neighbouring IDs); the candidate platform box is used solely to check that it
 * fits, never to move or grow the strip. The strip is then recognised again on its own and must
 * reproduce exactly the same train, platform and time with no extra cells.
 *
 * Note: the same recogniser reads both images, so errors can be correlated. This is a context-
 * sensitivity check (does the answer survive removing neighbouring rows?), not an independent oracle.
 */
class StripCheck(
    private val heightFactor: Float = 0.80f,
    private val gapFactor: Float = 0.45f,
    private val marginPx: Float = 2f,
) {
    /** Crop rectangle in full-frame pixels: full width, rows [top, bottom). */
    data class Strip(val top: Int, val bottom: Int, val width: Int)

    fun plan(c: Candidate, frameWidth: Int, frameHeight: Int): Strip? {
        val halfH = minOf(heightFactor * c.trainBox.height, gapFactor * c.rowGap)
        val cy = c.trainBox.centerY
        val top = cy - halfH
        val bottom = cy + halfH
        if (top < 0 || bottom > frameHeight) return null
        val band = Box(0f, top, frameWidth.toFloat(), bottom)
        val m = marginPx
        // Both ends of the row must fit inside the ID-derived band…
        if (!band.contains(c.trainBox.inset(-m)) || !band.contains(c.pfBox.inset(-m))) return null
        // …and no other row's ID may intrude.
        if (c.anchors.any { it != c.trainBox && it.intersects(band) }) return null
        return Strip(top.toInt(), kotlin.math.ceil(bottom).toInt(), frameWidth)
    }

    /** [stripFrame] is the OCR of the crop, in crop-local coordinates. */
    fun verify(c: Candidate, strip: Strip, stripFrame: OcrFrame): Reject? {
        val dy = strip.top.toFloat()
        val tokens = stripFrame.tokens.map { it.copy(box = it.box.offset(0f, dy)) }
        val l = c.layout
        val ids = tokens.filter { l.inTrain(it.box) }
        val pfs = tokens.filter { l.inPf(it.box) }
        val times = tokens.filter { l.inTime(it.box) }
        if (ids.size != 1 || ids[0].text != c.train) return Reject.STRIP_MISMATCH
        if (pfs.size != 1 || pfs[0].text != c.pf) return Reject.STRIP_MISMATCH
        if (times.size != 1 || times[0].text != c.time) return Reject.STRIP_MISMATCH
        // The reread cell must be the same physical cell, not a different one that happens to match.
        if (abs(pfs[0].box.centerX - c.pfBox.centerX) > c.pfBox.width + c.rowHeight) return Reject.STRIP_MISMATCH
        return null
    }
}

fun Box.inset(d: Float) = Box(left + d, top + d, right - d, bottom - d)
