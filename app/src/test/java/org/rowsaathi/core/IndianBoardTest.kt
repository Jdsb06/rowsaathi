package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Indian LED/LCD board formats: merged cells, TRAIN NO./TRAIN NAME headers, A/D column, "D06" platforms. */
class IndianBoardTest {
    /** A token with evenly spaced per-character boxes, like ML Kit symbols. */
    private fun tok(text: String, x: Float, y: Float, cw: Float = 20f, h: Float = 30f) =
        Token(text, Box(x, y - h, x + cw * text.length, y), text.indices.map { Box(x + cw * it, y - h, x + cw * (it + 1), y) })

    @Test fun splitsMergedTimeFlagPlatform() {
        val parts = TokenSplit.split(tok("22:45A2", 800f, 300f))
        assertEquals(listOf("22:45", "A", "2"), parts.map { it.text })
        assertEquals(800f, parts[0].box.left); assertEquals(900f, parts[1].box.left); assertEquals(920f, parts[2].box.left)
    }

    @Test fun splitsFlagPlatformAndHeader() {
        assertEquals(listOf("D", "06"), TokenSplit.split(tok("D06", 0f, 30f)).map { it.text })
        assertEquals(listOf("AD", "PFNo"), TokenSplit.split(tok("ADPFNo", 0f, 30f)).map { it.text })
        assertEquals(listOf("EXPRES", "22:25", "D", "2"), TokenSplit.split(tok("EXPRES22:25D2", 0f, 30f)).map { it.text })
    }

    @Test fun neverSplitsPlainCellsOrTokensWithoutCharBoxes() {
        for (s in listOf("12627", "16:25", "6", "12", "TRAIN", "PF")) assertEquals(listOf(s), TokenSplit.split(tok(s, 0f, 30f)).map { it.text })
        assertEquals(1, TokenSplit.split(Token("22:45A2", Box(0f, 0f, 140f, 30f))).size)
        // Unknown merge (time + something else) is left alone, so it is refused later rather than guessed.
        assertEquals(1, TokenSplit.split(tok("22:45X2", 0f, 30f)).size)
    }

    /** Lucknow-style board: Train No. | Train Name | Exp.Time | A/D | PFNo, with merged time/flag/platform cells. */
    private fun lucknow(rows: List<Triple<String, String, String>>, merge: Boolean = true): OcrFrame {
        val t = ArrayList<Token>()
        t += tok("Train", 60f, 100f); t += tok("No.", 170f, 100f)
        t += tok("Train", 400f, 100f); t += tok("Name", 510f, 100f)
        t += tok("Exp.Time", 800f, 100f)
        t += tok("ADPFNo", 1000f, 100f)
        rows.forEachIndexed { i, (id, time, pf) ->
            val y = 160f + 56f * i
            t += tok(id, 60f, y); t += tok("EXPRESS", 400f, y)
            if (merge) t += tok("${time}D$pf", 800f, y) else { t += tok(time, 800f, y); t += tok("D", 1000f, y); t += tok(pf, 1040f, y) }
        }
        return OcrFrame(1280, 720, TokenSplit.splitAll(t))
    }

    private val rows = listOf(Triple("12231", "22:25", "2"), Triple("04651", "22:30", "5"), Triple("12558", "22:45", "12"), Triple("19402", "22:55", "3"))

    @Test fun readsLucknowStyleBoard() {
        val m = PairMatcher()
        for ((id, _, pf) in rows) {
            val r = m.match(lucknow(rows, merge = false), id)
            assertTrue("$id: $r", r is MatchResult.Match)
            assertEquals(pf, (r as MatchResult.Match).candidate.pf)
        }
    }

    @Test fun leadingZeroPlatformIsNormalised() {
        val r = PairMatcher().match(lucknow(listOf(Triple("12231", "22:25", "06"), Triple("12558", "22:45", "12")), merge = false), "12231")
        assertEquals("6", (r as MatchResult.Match).candidate.pf)
    }

    @Test fun twoTrainHeadersWithoutNoAreStillRefused() {
        val f = lucknow(rows, merge = false)
        val noNo = f.copy(tokens = f.tokens.filter { it.text != "No." })
        assertEquals(MatchResult.NoMatch(Reject.HEADERS_DUPLICATED), PairMatcher().match(noNo, "12231"))
    }

    @Test fun adFlagIsNeverTakenAsPlatform() {
        // Platform cell missing: the A/D flag next to it must not be read as the platform.
        val f = lucknow(rows, merge = false)
        val noPf = f.copy(tokens = f.tokens.filterNot { it.text == "5" })
        val r = PairMatcher().match(noPf, "04651")
        assertTrue("$r", r is MatchResult.NoMatch)
    }

    @Test fun platformValueStripsOnlyLeadingZero() {
        assertEquals("6", PairMatcher.platformValue("06")); assertEquals("10", PairMatcher.platformValue("10"))
        assertNull(Regex("x").find("6"))
    }

    @Test fun implausiblePlatformIsRefused() {
        // LED "06" misread as "86" must never be announced.
        val r = PairMatcher().match(lucknow(listOf(Triple("12231", "22:25", "86"), Triple("12558", "22:45", "12")), merge = false), "12231")
        assertEquals(MatchResult.NoMatch(Reject.PF_INVALID), r)
    }

    @Test fun flagInPlatformColumnIsIgnored() {
        val f = lucknow(rows, merge = false)
        val shifted = f.copy(tokens = f.tokens.map { if (it.text == "D" && it.box.centerY < 200f) it.copy(box = it.box.offset(40f, 0f)) else it })
        assertEquals("2", (PairMatcher().match(shifted, "12231") as MatchResult.Match).candidate.pf)
    }
}
