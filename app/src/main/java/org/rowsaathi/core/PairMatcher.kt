package org.rowsaathi.core

import kotlin.math.abs

/** Why a frame (or strip) did not yield a pair. No candidate number is ever attached to a rejection. */
enum class Reject {
    NO_TEXT, HEADERS_MISSING, HEADERS_DUPLICATED, HEADERS_MISALIGNED, SKEWED,
    TARGET_NOT_FOUND, TARGET_DUPLICATED, TOO_FEW_ROWS, ROWS_TOO_CLOSE, CLIPPED,
    PF_MISSING, PF_AMBIGUOUS, PF_INVALID, PF_OTHER_ROW, TIME_MISSING,
    STRIP_UNSAFE, STRIP_MISMATCH,
}

/** Column x-bands derived from header positions; shared by the full-frame match and the strip check. */
data class Layout(
    val trainLeft: Float, val trainTol: Float,
    val timeLeft: Float, val timeTol: Float,
    val pfLeft: Float, val pfTol: Float,
    /** dy/dx of the header baseline (tilt), used to predict where a row sits at another x. */
    val slope: Float,
    /** Centre and height of the TRAIN header, so "below the headers" is judged along the tilted line. */
    val headerX: Float, val headerY: Float, val headerH: Float,
) {
    /** Body token: its centre lies clearly below the tilt-corrected header line (not merely below the lowest header box). */
    fun isBody(b: Box) = b.centerY - (headerY + slope * (b.centerX - headerX)) > 0.9f * headerH
    fun inTrain(b: Box) = abs(b.left - trainLeft) <= trainTol
    fun inTime(b: Box) = abs(b.left - timeLeft) <= timeTol
    fun inPf(b: Box) = abs(b.left - pfLeft) <= pfTol
}

/** A spatially matched (train, platform) pair from one frame. */
data class Candidate(
    val train: String,
    val pf: String,
    val time: String,
    val trainBox: Box,
    val pfBox: Box,
    val layout: Layout,
    /** Median train-ID height and the nearest centre gap from the target to another train anchor. */
    val rowHeight: Float,
    val rowGap: Float,
    /** Boxes of every train-ID anchor in the TRAIN column (needed by the strip geometry). */
    val anchors: List<Box>,
)

sealed interface MatchResult {
    data class Match(val candidate: Candidate) : MatchResult
    data class NoMatch(val reason: Reject) : MatchResult
}

/** Tunable gates. Defaults are the frozen development configuration (see docs/EXPERIMENTS.md). */
data class MatchConfig(
    val columnTolFraction: Float = 0.25f,
    val maxSlope: Float = 0.105f,         // ≈ 6° (widened from 2.9° after the envelope sweep, ADR-012)
    val headerRowTolFraction: Float = 0.6f,
    val rowTolHeight: Float = 0.55f,
    val rowTolGap: Float = 0.32f,
    val minGapOverHeight: Float = 1.4f,
    val edgeMarginPx: Float = 2f,
)

/**
 * Strict geometric matcher for the prototype layout: headers TRAIN … TIME … PF on one near-horizontal
 * line, five-digit train IDs left-aligned under TRAIN, a platform 1–99 left-aligned under PF.
 * Pure function of (frame, target). Never falls back to the "nearest number".
 */
class PairMatcher(private val cfg: MatchConfig = MatchConfig()) {

    fun layout(frame: OcrFrame): Pair<Layout?, Reject?> {
        if (frame.tokens.isEmpty()) return null to Reject.NO_TEXT
        fun header(names: Set<String>) = frame.tokens.filter { norm(it.text) in names }
        val train = header(TRAIN_HEADERS); val time = header(TIME_HEADERS); val pf = header(PF_HEADERS)
        if (train.isEmpty() || time.isEmpty() || pf.isEmpty()) return null to Reject.HEADERS_MISSING
        if (train.size > 1 || time.size > 1 || pf.size > 1) return null to Reject.HEADERS_DUPLICATED
        val t = train[0].box; val ti = time[0].box; val p = pf[0].box
        if (!(t.left < ti.left && ti.left < p.left)) return null to Reject.HEADERS_MISALIGNED
        val slope = (p.centerY - t.centerY) / (p.centerX - t.centerX)
        if (abs(slope) > cfg.maxSlope) return null to Reject.SKEWED
        // TIME must sit on the same header line (after tilt correction).
        val predicted = t.centerY + slope * (ti.centerX - t.centerX)
        if (abs(ti.centerY - predicted) > cfg.headerRowTolFraction * t.height) return null to Reject.HEADERS_MISALIGNED
        val dest = frame.tokens.firstOrNull { norm(it.text) in DEST_HEADERS }?.box
        val nextAfterTrain = if (dest != null && dest.left > t.left && dest.left < ti.left) dest.left else ti.left
        return Layout(
            trainLeft = t.left, trainTol = cfg.columnTolFraction * (nextAfterTrain - t.left),
            timeLeft = ti.left, timeTol = cfg.columnTolFraction * (p.left - ti.left),
            pfLeft = p.left, pfTol = cfg.columnTolFraction * (p.left - ti.left),
            slope = slope, headerX = t.centerX, headerY = t.centerY, headerH = maxOf(t.height, ti.height, p.height),
        ) to null
    }

    fun match(frame: OcrFrame, target: String): MatchResult {
        val (layout, why) = layout(frame)
        if (layout == null) return MatchResult.NoMatch(why!!)
        val body = frame.tokens.filter { layout.isBody(it.box) }
        val anchors = body.filter { layout.inTrain(it.box) && TRAIN_ID.matches(it.text) }
        val targets = anchors.filter { it.text == target }
        if (targets.isEmpty()) return MatchResult.NoMatch(Reject.TARGET_NOT_FOUND)
        if (targets.size > 1) return MatchResult.NoMatch(Reject.TARGET_DUPLICATED)
        val tgt = targets[0]
        if (anchors.size < 2) return MatchResult.NoMatch(Reject.TOO_FEW_ROWS)

        val h = anchors.map { it.box.height }.sorted().let { it[it.size / 2] }
        val others = anchors.filter { it !== tgt }
        val gap = others.minOf { abs(it.box.centerY - tgt.box.centerY) }
        if (gap <= cfg.minGapOverHeight * h) return MatchResult.NoMatch(Reject.ROWS_TOO_CLOSE)
        val tolY = minOf(cfg.rowTolHeight * h, cfg.rowTolGap * gap)

        fun rowY(anchor: Box, x: Float) = anchor.centerY + layout.slope * (x - anchor.centerX)
        fun onRow(anchor: Box, b: Box) = abs(b.centerY - rowY(anchor, b.centerX)) <= tolY

        // Every token in the PF column on the target's row: must be exactly one.
        val pfCells = body.filter { layout.inPf(it.box) && onRow(tgt.box, it.box) }
        if (pfCells.isEmpty()) return MatchResult.NoMatch(Reject.PF_MISSING)
        if (pfCells.size > 1) return MatchResult.NoMatch(Reject.PF_AMBIGUOUS)
        val pf = pfCells[0]
        if (!PLATFORM.matches(pf.text)) return MatchResult.NoMatch(Reject.PF_INVALID)
        // The platform must not also be plausibly owned by another row.
        if (others.any { onRow(it.box, pf.box) }) return MatchResult.NoMatch(Reject.PF_OTHER_ROW)

        val times = body.filter { layout.inTime(it.box) && onRow(tgt.box, it.box) }
        if (times.size != 1 || !TIME.matches(times[0].text)) return MatchResult.NoMatch(Reject.TIME_MISSING)

        if (clipped(tgt.box, frame) || clipped(pf.box, frame)) return MatchResult.NoMatch(Reject.CLIPPED)

        return MatchResult.Match(
            Candidate(tgt.text, pf.text, times[0].text, tgt.box, pf.box, layout, h, gap, anchors.map { it.box })
        )
    }

    private fun clipped(b: Box, f: OcrFrame) = b.left <= cfg.edgeMarginPx || b.top <= cfg.edgeMarginPx ||
        b.right >= f.width - cfg.edgeMarginPx || b.bottom >= f.height - cfg.edgeMarginPx

    companion object {
        /** Header aliases (exact after uppercasing and dropping dots/colons). Body tokens are never normalised. */
        val TRAIN_HEADERS = setOf("TRAIN", "TRAINNO", "TRNO")
        val TIME_HEADERS = setOf("TIME", "DEP", "DEPT", "DEPARTURE", "ETD")
        val PF_HEADERS = setOf("PF", "PLATFORM", "PLAT", "PLT")
        val DEST_HEADERS = setOf("DESTINATION", "DEST")
        fun norm(t: String) = t.trim().uppercase().replace(".", "").replace(":", "")
        val TRAIN_ID = Regex("^[0-9]{5}$")
        val PLATFORM = Regex("^[1-9][0-9]?$")
        val TIME = Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$")
    }
}

/**
 * Evaluation-only baseline (condition A): exact ID anywhere + nearest platform-looking number to its
 * right by vertical distance, no gates. Never used for passenger output.
 */
object NaiveBaseline {
    fun match(frame: OcrFrame, target: String): Pair<String, String>? {
        val t = frame.tokens.firstOrNull { it.text == target } ?: return null
        val pf = frame.tokens
            .filter { PairMatcher.PLATFORM.matches(it.text) && it.box.left > t.box.right }
            .minByOrNull { abs(it.box.centerY - t.box.centerY) } ?: return null
        return target to pf.text
    }
}
