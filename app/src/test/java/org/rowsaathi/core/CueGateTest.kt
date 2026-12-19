package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CueGateTest {
    private val s = 1_000_000_000L

    @Test fun singleNoisyFrameNeverSpeaks() {
        val g = CueGate(repeats = 3)
        assertNull(g.offer(Reject.HEADERS_MISSING, 0))
        assertNull(g.offer(null, s / 5))
        assertNull(g.offer(Reject.HEADERS_MISSING, 2 * s / 5))
        assertNull(g.offer(Reject.PF_MISSING, 3 * s / 5))
    }

    @Test fun repeatedReasonSpeaksOnceThenStaysQuiet() {
        val g = CueGate(repeats = 3)
        assertNull(g.offer(Reject.PF_MISSING, 0))
        assertNull(g.offer(Reject.PF_MISSING, s / 5))
        assertEquals(CueGate.cueFor(Reject.PF_MISSING), g.offer(Reject.PF_MISSING, 2 * s / 5))
        for (i in 3..20) assertNull(g.offer(Reject.PF_MISSING, i * s / 5))
    }

    @Test fun newReasonWaitsForTheGap() {
        val g = CueGate(repeats = 2, gapNanos = 3 * s / 2)
        g.offer(Reject.NO_TEXT, 0); assertEquals(CueGate.cueFor(Reject.NO_TEXT), g.offer(Reject.NO_TEXT, s / 5))
        g.offer(Reject.SKEWED, 2 * s / 5); assertNull(g.offer(Reject.SKEWED, 3 * s / 5))
        assertEquals(CueGate.cueFor(Reject.SKEWED), g.offer(Reject.SKEWED, 2 * s))
    }

    @Test fun cuesNeverMentionAPlatformNumberOrWalking() {
        for (r in Reject.values()) {
            val c = CueGate.cueFor(r) ?: continue
            assert(c.none { it.isDigit() }) { c }
            assert(!c.contains("walk", true) && !c.contains("go to", true)) { c }
        }
    }
}
