package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanControllerTest {
    private val ms = 1_000_000L

    private fun stripOf(c: ScanController, f: OcrFrame): OcrFrame {
        val s = (c.state as ScanController.State.CheckingStrip).strip
        return OcrFrame(s.outWidth, s.outHeight, f.tokens.filter { it.box.centerY > s.top && it.box.centerY < s.bottom }
            .map { it.copy(box = s.toStrip(it.box)) })
    }

    @Test fun happyPathReadsAfterThreeFramesAndStrip() {
        val c = ScanController()
        val g = c.start("12627", 0)
        c.onFrame(g, Boards.frame(ts = 1)); c.onFrame(g, Boards.frame(ts = 250 * ms))
        val st = c.onFrame(g, Boards.frame(ts = 500 * ms))
        assertTrue(st is ScanController.State.CheckingStrip)
        val r = c.onStrip(g, stripOf(c, Boards.frame()), 600 * ms)
        assertTrue(r is ScanController.State.Read && r.candidate.pf == "6")
    }

    @Test fun staleCallbacksAreDropped() {
        val c = ScanController()
        val g1 = c.start("12627", 0)
        c.onFrame(g1, Boards.frame(ts = 1)); c.onFrame(g1, Boards.frame(ts = 250 * ms)); c.onFrame(g1, Boards.frame(ts = 500 * ms))
        val strip = stripOf(c, Boards.frame())
        val g2 = c.start("12672", 700 * ms) // new scan before strip result returns
        assertEquals(ScanController.State.Scanning(0, null), c.onStrip(g1, strip, 800 * ms))
        assertTrue(g2 != g1)
        c.cancel()
        assertEquals(ScanController.State.Idle, c.onFrame(g2, Boards.frame(ts = 900 * ms)))
    }

    @Test fun timeoutWithoutAnyFrameFailsClosed() {
        val c = ScanController(); c.start("12627", 0)
        assertEquals(ScanController.State.Retry(ScanController.RetryReason.TIMEOUT), c.onTick(4_100 * ms))
    }

    @Test fun coveredPlatformTimesOutAsPlatformUnclear() {
        val c = ScanController(); val g = c.start("12627", 0)
        val covered = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = null) }
        for (i in 1..8) c.onFrame(g, Boards.frame(covered, ts = i * 250 * ms))
        assertEquals(ScanController.State.Retry(ScanController.RetryReason.PLATFORM_UNCLEAR), c.onTick(4_100 * ms))
    }

    @Test fun missingTrainReportsNotVisible() {
        val c = ScanController(); val g = c.start("99999", 0)
        for (i in 1..5) c.onFrame(g, Boards.frame(ts = i * 250 * ms))
        assertEquals(ScanController.State.Retry(ScanController.RetryReason.TARGET_NOT_FOUND), c.onTick(4_100 * ms))
    }

    @Test fun displayChangeEndsScanImmediately() {
        val c = ScanController(); val g = c.start("12627", 0)
        c.onFrame(g, Boards.frame(ts = 1))
        val changed = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = "11") }
        assertEquals(ScanController.State.Retry(ScanController.RetryReason.DISPLAY_CHANGED), c.onFrame(g, Boards.frame(changed, ts = 250 * ms)))
    }

    @Test fun rescanAfterSuccessStartsClean() {
        val c = ScanController(); var g = c.start("12627", 0)
        c.onFrame(g, Boards.frame(ts = 1)); c.onFrame(g, Boards.frame(ts = 250 * ms)); c.onFrame(g, Boards.frame(ts = 500 * ms))
        c.onStrip(g, stripOf(c, Boards.frame()), 600 * ms)
        g = c.start("12627", 10_000 * ms)
        assertEquals(ScanController.State.Scanning(0, null), c.state)
        assertEquals(ScanController.State.Scanning(1, null), c.onFrame(g, Boards.frame(ts = 10_001 * ms)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonFiveDigitTarget() { ScanController().start("1262", 0) }
}
