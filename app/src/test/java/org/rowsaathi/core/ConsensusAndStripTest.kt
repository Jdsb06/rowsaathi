package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsensusAndStripTest {
    private val m = PairMatcher()
    private val ms = 1_000_000L

    private fun feed(c: Consensus, f: OcrFrame) = c.offer(m.match(f, "12627"), f)

    @Test fun threeAgreeingFramesAgree() {
        val c = Consensus()
        assertEquals(Consensus.State.Collecting(1), feed(c, Boards.frame(ts = 0)))
        assertEquals(Consensus.State.Collecting(2), feed(c, Boards.frame(ts = 250 * ms, dx = 3f)))
        val s = feed(c, Boards.frame(ts = 500 * ms, dy = 2f))
        assertTrue(s is Consensus.State.Agreed && s.candidate.pf == "6")
    }

    @Test fun rejectedFrameClearsStreak() {
        val c = Consensus()
        feed(c, Boards.frame(ts = 0)); feed(c, Boards.frame(ts = 250 * ms))
        val noTime = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(time = null) }
        assertEquals(Consensus.State.Collecting(0), feed(c, Boards.frame(noTime, ts = 500 * ms)))
        assertEquals(Consensus.State.Collecting(1), feed(c, Boards.frame(ts = 750 * ms)))
    }

    @Test fun unreadPlatformFrameNeitherVotesNorClears() {
        // ADR-017: OCR sometimes drops a lone digit; that frame adds nothing and removes nothing.
        val c = Consensus()
        feed(c, Boards.frame(ts = 0)); feed(c, Boards.frame(ts = 250 * ms))
        val covered = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = null) }
        assertEquals(Consensus.State.Collecting(2), feed(c, Boards.frame(covered, ts = 500 * ms)))
        assertTrue(feed(c, Boards.frame(ts = 750 * ms)) is Consensus.State.Agreed)
    }

    @Test fun boardWithPlatformAlwaysCoveredNeverAgrees() {
        val c = Consensus()
        val covered = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = null) }
        for (i in 0 until 12) assertEquals(Consensus.State.Collecting(0), feed(c, Boards.frame(covered, ts = i * 250 * ms)))
    }

    @Test fun blankFlickerFrameNeitherVotesNorClears() {
        val c = Consensus()
        feed(c, Boards.frame(ts = 0)); feed(c, Boards.frame(ts = 250 * ms))
        assertEquals(Consensus.State.Collecting(2), feed(c, Boards.frame(Boards.DEFAULT.map { it.copy(train = null, pf = null, time = null, dest = "") }, ts = 500 * ms)))
        assertTrue(feed(c, Boards.frame(ts = 750 * ms)) is Consensus.State.Agreed)
    }

    @Test fun platformChangeMidScanEndsScan() {
        val c = Consensus()
        feed(c, Boards.frame(ts = 0)); feed(c, Boards.frame(ts = 250 * ms))
        val changed = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = "12") }
        assertEquals(Consensus.State.Changed, feed(c, Boards.frame(changed, ts = 500 * ms)))
        // Terminal: even agreeing frames afterwards cannot revive the scan.
        assertEquals(Consensus.State.Changed, feed(c, Boards.frame(ts = 750 * ms)))
    }

    @Test fun changeAfterTwoVotesThroughARejectStillDetected() {
        val c = Consensus()
        feed(c, Boards.frame(ts = 0)); feed(c, Boards.frame(ts = 250 * ms))
        feed(c, Boards.frame(Boards.DEFAULT.map { it.copy(pf = null) }, ts = 500 * ms))
        val changed = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = "3") }
        assertEquals(Consensus.State.Changed, feed(c, Boards.frame(changed, ts = 750 * ms)))
    }

    @Test fun largeMovementOrSlowFramesRestartStreak() {
        val c = Consensus()
        feed(c, Boards.frame(ts = 0)); feed(c, Boards.frame(ts = 250 * ms))
        assertEquals(Consensus.State.Collecting(1), feed(c, Boards.frame(ts = 500 * ms, dy = 60f)))
        val d = Consensus()
        feed(d, Boards.frame(ts = 0)); feed(d, Boards.frame(ts = 250 * ms))
        assertEquals(Consensus.State.Collecting(1), feed(d, Boards.frame(ts = 2_000 * ms)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun sameFrameCannotVoteTwice() {
        val c = Consensus(); val f = Boards.frame(ts = 5)
        feed(c, f); feed(c, f)
    }

    // ---- Strip ----

    private fun cand(f: OcrFrame = Boards.frame()) = (m.match(f, "12627") as MatchResult.Match).candidate

    /** OCR of the strip as it would come back: tokens of the full frame inside the band, crop-local. */
    private fun stripOcr(full: OcrFrame, s: StripCheck.Strip, edit: (List<Token>) -> List<Token> = { it }) =
        OcrFrame(s.outWidth, s.outHeight, edit(full.tokens.filter { s.deskew(it.box.centerX, it.box.centerY).second.let { y -> y > s.top && y < s.bottom } }
            .map { it.copy(box = s.toStrip(it.box)) }))

    @Test fun stripIsDefinedByTrainIdsOnlyNotByPlatformBox() {
        val sc = StripCheck()
        val c = cand()
        val moved = c.copy(pfBox = c.pfBox.offset(0f, 9f))
        val a = sc.plan(c, 1280, 720); val b = sc.plan(moved, 1280, 720)
        assertNotNull(a)
        // Moving the platform box can only make the strip unsafe (null); it never moves the strip.
        assertTrue(b == null || b == a)
    }

    @Test fun agreeingStripPasses() {
        val f = Boards.frame(); val c = cand(f); val sc = StripCheck()
        val s = sc.plan(c, f.width, f.height)!!
        assertNull(sc.verify(c, s, stripOcr(f, s)))
    }

    @Test fun tiltedBoardStripIsDeskewedAndRoundTrips() {
        val f = Boards.frame(slope = 0.04f); val c = cand(f); val sc = StripCheck()
        val s = sc.plan(c, f.width, f.height)
        assertNotNull("tilted but supported board must get a strip", s)
        val back = s!!.fromStrip(s.toStrip(c.pfBox))
        assertTrue(kotlin.math.abs(back.centerX - c.pfBox.centerX) < 0.5f && kotlin.math.abs(back.centerY - c.pfBox.centerY) < 0.5f)
        assertNull(sc.verify(c, s, stripOcr(f, s)))
    }

    @Test fun smallTextIsUpscaled() {
        val f = Boards.frame(textH = 14f, charW = 10f, rowGap = 40f); val c = cand(f)
        val s = StripCheck().plan(c, f.width, f.height)!!
        assertTrue(s.scale > 2f && s.outHeight >= 32)
    }

    @Test fun stripMismatchVetoesWrongFullFrameRead() {
        val f = Boards.frame(); val c = cand(f); val sc = StripCheck()
        val s = sc.plan(c, f.width, f.height)!!
        // Re-read sees "8" where the full frame read "6": veto.
        val r = sc.verify(c, s, stripOcr(f, s) { ts -> ts.map { if (it.text == "6") it.copy(text = "8") else it } })
        assertEquals(Reject.STRIP_MISMATCH, r)
        // Missing PF in reread: veto.
        assertEquals(Reject.STRIP_MISMATCH, sc.verify(c, s, stripOcr(f, s) { ts -> ts.filter { it.text != "6" } }))
        // Extra token in PF column: veto.
        assertEquals(Reject.STRIP_MISMATCH, sc.verify(c, s, stripOcr(f, s) { ts -> ts + Token("4", ts.first { it.text == "6" }.box.offset(4f, 0f)) }))
    }

    @Test fun correlatedErrorSurvivesBothReadsDocumentedLimitation() {
        // If OCR misreads 6 as 8 in BOTH the full frame and the strip, the check passes with the wrong value.
        val rows = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = "8") }
        val f = Boards.frame(rows); val c = cand(f); val sc = StripCheck()
        val s = sc.plan(c, f.width, f.height)!!
        assertNull(sc.verify(c, s, stripOcr(f, s)))
    }
}
