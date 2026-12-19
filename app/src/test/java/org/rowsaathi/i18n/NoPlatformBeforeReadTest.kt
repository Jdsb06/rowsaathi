package org.rowsaathi.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rowsaathi.core.Boards
import org.rowsaathi.core.CueGate
import org.rowsaathi.core.OcrFrame
import org.rowsaathi.core.Reject
import org.rowsaathi.core.ScanController
import org.rowsaathi.core.ScanController.RetryReason
import org.rowsaathi.core.ScanController.State

/**
 * The safety rule behind the voice: nothing the phone says or shows names a platform unless the whole
 * scan succeeded (agreeing frames and the strip check). Checked in English and Hindi, on the real
 * strings files and the real ScanController.
 */
class NoPlatformBeforeReadTest {
    private val ms = 1_000_000L

    // Board rows: 12672 -> platform 4, 12677 -> platform 9. Neither train number contains its own platform digit,
    // so a platform word in the output can only have come from the platform.
    private val cases = listOf("12672" to "4", "12677" to "9")

    private fun tokens(t: String) = t.split(Regex("[\\s,.…·।:;()]+")).filter { it.isNotEmpty() }

    private fun mentionsPlatform(l: Lang, text: String, pf: String): Boolean {
        val word = ResFiles.source(l).get("digit_$pf")
        return tokens(text).any { it == pf || it == word }
    }

    private fun assertQuiet(l: Lang, u: Utterance?, pf: String, where: String) {
        if (u == null) return
        assertFalse("$l $where shown: ${u.shown}", mentionsPlatform(l, u.shown, pf))
        assertFalse("$l $where spoken: ${u.spoken}", mentionsPlatform(l, u.spoken, pf))
    }

    private fun stripOf(c: ScanController, f: OcrFrame): OcrFrame {
        val s = (c.state as State.CheckingStrip).strip
        return OcrFrame(s.outWidth, s.outHeight, f.tokens.filter { it.box.centerY > s.top && it.box.centerY < s.bottom }
            .map { it.copy(box = s.toStrip(it.box)) })
    }

    @Test fun cueTableMatchesCoreAndNeverHasANumber() {
        for (r in Reject.values()) assertEquals("cue coverage for $r", CueGate.cueFor(r) != null, Lines.cueKey(r) != null)
        for (l in Lang.values()) for (r in Reject.values()) {
            val c = ResFiles.lines(l).cue(r) ?: continue
            assertTrue("$l $r: $c", c.none { it.isDigit() || it in '\u0966'..'\u096F' })
            assertFalse("$l $r: $c", c.contains('%'))
            val words = (0..9).map { ResFiles.source(l).get("digit_$it") }
            assertTrue("$l $r digit word in cue: $c", tokens(c).none { it in words })
        }
    }

    @Test fun everyNonReadStateIsQuietAboutThePlatform() {
        for (l in Lang.values()) for ((train, pf) in cases) {
            val lines = ResFiles.lines(l)
            for (r in Reject.values()) for (votes in 0..2)
                assertQuiet(l, lines.forState(State.Scanning(votes, r), train), pf, "scanning $r")
            for (why in RetryReason.values()) assertQuiet(l, lines.forState(State.Retry(why), train), pf, "retry $why")
            assertQuiet(l, lines.forState(State.Idle, train), pf, "idle")
        }
    }

    private fun drive(l: Lang, train: String, pf: String, frames: List<OcrFrame>, finish: (ScanController, Int) -> State?): List<Utterance> {
        val lines = ResFiles.lines(l)
        val c = ScanController()
        val g = c.start(train, 0)
        val said = ArrayList<Utterance>()
        for ((i, f) in frames.withIndex()) {
            val st = c.onFrame(g, f)
            lines.forState(st, train)?.let { said += it }
            if (st !is State.Scanning) break
            if (i == frames.size - 1) finish(c, g)?.let { s -> lines.forState(s, train)?.let { said += it } }
        }
        return said
    }

    @Test fun scansThatDoNotSucceedNeverSayThePlatformEvenWhenTheBoardShowsIt() {
        for (l in Lang.values()) for ((train, pf) in cases) {
            val rows = Boards.DEFAULT
            fun f(i: Int, r: List<Boards.Row> = rows) = Boards.frame(r, ts = i * 250 * ms)
            // 1) only two agreeing frames, then the 4 s deadline passes
            assertNoneSay(l, pf, drive(l, train, pf, listOf(f(1), f(2))) { c, _ -> c.onTick(4_100 * ms) })
            // 2) display changes after the first frame
            val changed = rows.map { if (it.train == train) it.copy(pf = "11") else it }
            assertNoneSay(l, pf, drive(l, train, pf, listOf(f(1), f(2, changed))) { _, _ -> null })
            // 3) the platform is covered in every frame
            val covered = rows.map { if (it.train == train) it.copy(pf = null) else it }
            assertNoneSay(l, pf, drive(l, train, pf, (1..8).map { f(it, covered) }) { c, _ -> c.onTick(4_100 * ms) })
            // 4) three agreeing frames reach the strip check, which then fails: nothing may be said at CheckingStrip or after
            val said = ArrayList<Utterance>()
            val lines = ResFiles.lines(l)
            val c = ScanController(); val g = c.start(train, 0)
            c.onFrame(g, f(1)); c.onFrame(g, f(2))
            val st = c.onFrame(g, f(3))
            assertTrue(st is State.CheckingStrip)
            lines.forState(st, train)?.let { said += it }
            lines.forState(c.onStripFailed(g), train)?.let { said += it }
            assertNoneSay(l, pf, said)
        }
    }

    private fun assertNoneSay(l: Lang, pf: String, said: List<Utterance>) {
        assertTrue("nothing was said at all", said.isNotEmpty())
        for (u in said) assertQuiet(l, u, pf, "scan")
    }

    @Test fun aVerifiedReadSaysTheTrainAndPlatformDigitByDigit() {
        for (l in Lang.values()) for ((train, pf) in cases) {
            val lines = ResFiles.lines(l)
            val c = ScanController(); val g = c.start(train, 0)
            val full = Boards.frame(ts = 1)
            c.onFrame(g, full); c.onFrame(g, Boards.frame(ts = 250 * ms)); c.onFrame(g, Boards.frame(ts = 500 * ms))
            val read = c.onStrip(g, stripOf(c, Boards.frame()), 600 * ms)
            assertTrue(read is State.Read)
            val u = lines.forState(read, train)!!
            assertTrue("positive control: ${u.spoken}", mentionsPlatform(l, u.spoken, pf))
            val src = ResFiles.source(l)
            val trainWords = train.map { src.get("digit_$it") }.joinToString(" ")
            assertTrue("train read one by one: ${u.spoken}", u.spoken.contains(trainWords))
            assertTrue(u.spoken.none { it.isDigit() }) // no numeral left for the engine to read as a whole number
            assertTrue(u.shown.contains(train))
        }
    }

    @Test fun trainReadbackIsOneDigitAtATime() {
        val u = ResFiles.lines(Lang.HI).readback("12672")
        assertEquals("1 2 6 7 2", u.shown)
        assertEquals("ट्रेन एक दो छह सात दो", u.spoken)
        assertEquals("Train one two six seven two", ResFiles.lines(Lang.EN).readback("12672").spoken)
    }
}
