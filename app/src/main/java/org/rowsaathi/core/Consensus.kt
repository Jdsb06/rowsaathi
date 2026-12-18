package org.rowsaathi.core

import kotlin.math.abs

/**
 * Temporal verification across separate frames of ONE scan. Fields are never fused across frames:
 * each vote is a complete pair from one frame. A rejected frame or unstable geometry clears the streak;
 * a different valid platform for the same train in the same scan ends the scan as "display changed".
 */
class Consensus(
    private val required: Int = 3,
    private val windowNanos: Long = 1_600_000_000L,
    private val maxDrift: Float = 0.04f,
    /**
     * A frame in which the target simply is not seen (blank LED refresh, momentary occlusion) neither
     * votes nor clears the streak; the 1.6 s window still bounds the streak. Any frame that SEES the
     * target but fails a check (ambiguous PF, clipping…) still clears it. ADR-008.
     * Since ADR-017 a frame where the platform cell simply was not recognised (PF_MISSING) is also
     * neutral: OCR drops lone single digits in some live frames, and a missing cell contributes no value.
     */
    private val skipTargetAbsentFrames: Boolean = true,
) {
    sealed interface State {
        data class Collecting(val votes: Int) : State
        data class Agreed(val candidate: Candidate, val votes: Int) : State
        data object Changed : State
    }

    private data class Vote(val c: Candidate, val ts: Long, val w: Int, val h: Int)

    private val streak = ArrayList<Vote>()
    private val seenPlatforms = HashSet<String>()
    private var lastTs = Long.MIN_VALUE
    var terminal: State? = null
        private set

    fun offer(result: MatchResult, frame: OcrFrame): State {
        terminal?.let { return it }
        require(frame.timestampNanos > lastTs) { "frame reused or out of order" }
        lastTs = frame.timestampNanos
        val c = (result as? MatchResult.Match)?.candidate
        if (c == null) {
            val r = (result as MatchResult.NoMatch).reason
            if (skipTargetAbsentFrames && (r == Reject.NO_TEXT || r == Reject.TARGET_NOT_FOUND || r == Reject.PF_MISSING)) return State.Collecting(streak.size)
            streak.clear(); return State.Collecting(0)
        }

        seenPlatforms += c.pf
        if (seenPlatforms.size > 1) return State.Changed.also { terminal = it }

        val v = Vote(c, frame.timestampNanos, frame.width, frame.height)
        if (streak.isNotEmpty()) {
            val first = streak.first()
            if (v.ts - first.ts > windowNanos || !stable(first, v)) streak.clear()
        }
        streak += v
        return if (streak.size >= required) State.Agreed(c, streak.size).also { terminal = it }
        else State.Collecting(streak.size)
    }

    private fun stable(a: Vote, b: Vote): Boolean {
        fun near(p: Float, q: Float, dim: Int, gap: Float) = abs(p - q) <= maxDrift * dim && abs(p - q) < gap / 2f
        val gap = minOf(a.c.rowGap, b.c.rowGap)
        return a.c.train == b.c.train && a.c.pf == b.c.pf && a.c.time == b.c.time &&
            near(a.c.trainBox.centerX, b.c.trainBox.centerX, b.w, Float.MAX_VALUE) &&
            near(a.c.trainBox.centerY, b.c.trainBox.centerY, b.h, gap) &&
            near(a.c.pfBox.centerX, b.c.pfBox.centerX, b.w, Float.MAX_VALUE) &&
            near(a.c.pfBox.centerY, b.c.pfBox.centerY, b.h, gap)
    }
}
