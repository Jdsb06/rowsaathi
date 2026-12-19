package org.rowsaathi.core

/**
 * Live aiming guidance (ADR-018). Speaks one short cue when the same rejection repeats on
 * [repeats] consecutive frames, so a single noisy OCR frame never triggers speech. The same cue
 * is not repeated, and cues are at least [gapNanos] apart. Cues only describe how to aim the
 * phone; they never mention a platform value or tell the user to walk anywhere.
 */
class CueGate(private val repeats: Int = 2, private val gapNanos: Long = 1_500_000_000L) {
    private var run: Reject? = null
    private var runLen = 0
    private var lastCue: String? = null
    private var lastAt = Long.MIN_VALUE / 2

    fun reset() { run = null; runLen = 0; lastCue = null; lastAt = Long.MIN_VALUE / 2 }

    /** Feed each frame's rejection (null for a matched frame). Returns a cue to speak, or null. */
    fun offer(reject: Reject?, nowNanos: Long): String? {
        if (reject == null || reject != run) { run = reject; runLen = if (reject == null) 0 else 1 } else runLen++
        val cue = cueFor(reject) ?: return null
        if (runLen < repeats || cue == lastCue || nowNanos - lastAt < gapNanos) return null
        lastCue = cue; lastAt = nowNanos
        return cue
    }

    companion object {
        fun cueFor(r: Reject?): String? = when (r) {
            Reject.NO_TEXT -> "Board not in view. Aim at the display."
            Reject.HEADERS_MISSING, Reject.HEADERS_MISALIGNED, Reject.HEADERS_DUPLICATED -> "Include the TRAIN and PF headings. For a wide board, hold the phone sideways."
            Reject.SKEWED -> "Hold the phone level with the board."
            Reject.CLIPPED -> "Fit the whole board on screen."
            Reject.ROWS_TOO_CLOSE, Reject.TOO_FEW_ROWS -> "Zoom in while keeping both columns."
            Reject.TARGET_NOT_FOUND -> "Train not found yet. Move the phone slowly over the TRAIN column."
            Reject.PF_MISSING -> "Platform number not readable. Zoom in, or tilt slightly to avoid glare."
            Reject.PF_AMBIGUOUS, Reject.PF_OTHER_ROW -> "Rows are hard to separate. Zoom in on your row."
            else -> null
        }
    }
}
