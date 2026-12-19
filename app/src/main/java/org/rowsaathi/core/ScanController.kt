package org.rowsaathi.core

/**
 * Serialised scan state machine. All calls must come from one thread (the UI thread).
 * Every scan gets a new generation; callbacks carrying an old generation are dropped, so a late
 * OCR or strip result can never revive a cancelled or finished scan.
 *
 * Idle → Scanning → CheckingStrip → Read | Retry   (Retry also directly from Scanning)
 */
class ScanController(
    private val matcher: PairMatcher = PairMatcher(),
    private val stripCheck: StripCheck = StripCheck(),
    private val deadlineNanos: Long = 4_000_000_000L,
    private val consensusFactory: () -> Consensus = { Consensus() },
    private val led: LedBoard? = null,
) {
    /** Diagnostics for the metrics log only. */
    var lastStripWhy: String = ""
    sealed interface State {
        data object Idle : State
        data class Scanning(val votes: Int, val lastReject: Reject?) : State
        data class CheckingStrip(val candidate: Candidate, val strip: StripCheck.Strip) : State
        data class Read(val candidate: Candidate, val atNanos: Long) : State
        data class Retry(val why: RetryReason) : State
    }

    enum class RetryReason { TIMEOUT, DISPLAY_CHANGED, STRIP_UNSAFE, STRIP_MISMATCH, TARGET_NOT_FOUND, TARGET_DUPLICATED, PLATFORM_UNCLEAR, FRAMING }

    var state: State = State.Idle
        private set
    var generation = 0
        private set
    var target = ""
        private set

    /** Counters for metrics (per scan). */
    var framesMatched = 0; private set
    var framesSeen = 0; private set
    val rejectCounts = HashMap<Reject, Int>()
    /** Last frame the matcher rejected (diagnostics only: its tokens go to the debug log on a refusal). */
    var lastRejectedFrame: OcrFrame? = null; private set

    private var consensus = consensusFactory()
    private var startNanos = 0L

    fun start(target: String, nowNanos: Long): Int {
        require(PairMatcher.TRAIN_ID.matches(target)) { "target must be exactly 5 digits" }
        generation++
        this.target = target
        consensus = consensusFactory()
        startNanos = nowNanos
        framesSeen = 0; framesMatched = 0; rejectCounts.clear(); lastRejectedFrame = null
        state = State.Scanning(0, null)
        return generation
    }

    fun cancel() { generation++; state = State.Idle }

    /**
     * Decides one frame. Holds no scan state, so it may run off the UI thread (one caller at a time).
     * Headed boards go through [PairMatcher]. If that finds nothing and pixels are available, the LED
     * path tries (ADR-020). If both can read the board and disagree, the frame is refused.
     */
    fun evaluate(frame: OcrFrame, target: String, px: Gray? = null): MatchResult {
        val strict = matcher.match(frame, target)
        if (led == null || px == null) return strict
        if (strict is MatchResult.NoMatch && strict.reason !in LED_MAY_TRY) return strict
        val l = led.match(frame, target, px)
        return when {
            strict is MatchResult.NoMatch -> if (l is MatchResult.NoMatch && l.reason in LED_NOT_A_BOARD) strict else l
            l is MatchResult.Match && l.candidate.pf != (strict as MatchResult.Match).candidate.pf -> MatchResult.NoMatch(Reject.PF_INVALID)
            l is MatchResult.NoMatch && led.unsafe -> l
            else -> strict
        }
    }

    /** A whole-frame OCR result. Returns the new state (unchanged if stale). */
    fun onFrame(gen: Int, frame: OcrFrame, r: MatchResult = evaluate(frame, target)): State {
        if (gen != generation || state !is State.Scanning) return state
        framesSeen++
        if (r is MatchResult.NoMatch) { rejectCounts.merge(r.reason, 1, Int::plus); lastRejectedFrame = frame } else framesMatched++
        state = when (val s = consensus.offer(r, frame)) {
            is Consensus.State.Collecting -> State.Scanning(s.votes, (r as? MatchResult.NoMatch)?.reason)
            Consensus.State.Changed -> State.Retry(RetryReason.DISPLAY_CHANGED)
            // LED rows were already reread from the pixels, on every one of the agreeing frames.
            is Consensus.State.Agreed -> if (s.candidate.ledBand != null) State.Read(s.candidate, frame.timestampNanos) else stripCheck.plan(s.candidate, frame.width, frame.height).also { if (it == null) lastStripWhy = stripCheck.lastPlanWhy }
                ?.let { State.CheckingStrip(s.candidate, it) } ?: State.Retry(RetryReason.STRIP_UNSAFE)
        }
        return state
    }

    /** OCR of the strip cut from the agreeing frame (crop-local coordinates). */
    fun onStrip(gen: Int, stripFrame: OcrFrame, nowNanos: Long): State {
        val s = state
        if (gen != generation || s !is State.CheckingStrip) return state
        state = if (stripCheck.verify(s.candidate, s.strip, stripFrame) == null) State.Read(s.candidate, nowNanos)
        else State.Retry(RetryReason.STRIP_MISMATCH)
        return state
    }

    fun onStripFailed(gen: Int): State {
        if (gen == generation && state is State.CheckingStrip) state = State.Retry(RetryReason.STRIP_MISMATCH)
        return state
    }

    /** Monotonic tick; enforces the deadline for all stages even when no frame arrives. */
    fun onTick(nowNanos: Long): State {
        val s = state
        if ((s is State.Scanning || s is State.CheckingStrip) && nowNanos - startNanos > deadlineNanos) {
            state = State.Retry(timeoutReason())
        }
        return state
    }

    /** The most informative reason we can give after a timeout, never including a candidate value. */
    private fun timeoutReason(): RetryReason {
        val top = rejectCounts.maxByOrNull { it.value }?.key ?: return RetryReason.TIMEOUT
        return when (top) {
            Reject.TARGET_NOT_FOUND -> RetryReason.TARGET_NOT_FOUND
            Reject.TARGET_DUPLICATED -> RetryReason.TARGET_DUPLICATED
            Reject.PF_MISSING, Reject.PF_AMBIGUOUS, Reject.PF_INVALID, Reject.PF_OTHER_ROW, Reject.TIME_MISSING -> RetryReason.PLATFORM_UNCLEAR
            Reject.NO_TEXT, Reject.HEADERS_MISSING, Reject.HEADERS_DUPLICATED, Reject.HEADERS_MISALIGNED,
            Reject.SKEWED, Reject.CLIPPED, Reject.TOO_FEW_ROWS, Reject.ROWS_TOO_CLOSE -> RetryReason.FRAMING
            Reject.STRIP_UNSAFE, Reject.STRIP_MISMATCH -> RetryReason.TIMEOUT
        }
    }

    companion object {
        /** Refusals that can come from LED lettering, missing headings or tilt. Duplicates and ambiguous cells are final. */
        private val LED_MAY_TRY = setOf(Reject.HEADERS_MISSING, Reject.HEADERS_DUPLICATED, Reject.HEADERS_MISALIGNED, Reject.SKEWED,
            Reject.TARGET_NOT_FOUND, Reject.ROWS_TOO_CLOSE, Reject.TOO_FEW_ROWS, Reject.PF_MISSING, Reject.PF_INVALID, Reject.TIME_MISSING)
        private val LED_NOT_A_BOARD = setOf(Reject.HEADERS_MISSING, Reject.TOO_FEW_ROWS)
        /** Kept for callers that show the cue as on-screen text for the latest frame. */
        fun cueFor(r: Reject?): String? = CueGate.cueFor(r)
    }
}
