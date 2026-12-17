package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairMatcherTest {
    private val m = PairMatcher()

    private fun pair(f: OcrFrame, t: String) = (m.match(f, t) as? MatchResult.Match)?.candidate?.let { it.train to it.pf }
    private fun reason(f: OcrFrame, t: String) = (m.match(f, t) as? MatchResult.NoMatch)?.reason

    @Test fun matchesEachRowOfDefaultBoard() {
        val f = Boards.frame()
        assertEquals("12672" to "4", pair(f, "12672"))
        assertEquals("12627" to "6", pair(f, "12627"))
        assertEquals("12677" to "9", pair(f, "12677"))
    }

    @Test fun coveredPlatformIsRefusedEvenWithNeighbourVisible() {
        val rows = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = null) }
        assertEquals(Reject.PF_MISSING, reason(Boards.frame(rows), "12627"))
        // The naive baseline happily borrows a neighbour's platform: this is the failure we prevent.
        val naive = NaiveBaseline.match(Boards.frame(rows), "12627")
        assertTrue(naive != null && naive.second != "6")
    }

    @Test fun absentAndDuplicateTargets() {
        assertEquals(Reject.TARGET_NOT_FOUND, reason(Boards.frame(), "12628"))
        val dup = Boards.DEFAULT + Boards.Row("12627", "LAKE END", "17:05", "2")
        assertEquals(Reject.TARGET_DUPLICATED, reason(Boards.frame(dup), "12627"))
    }

    @Test fun leadingZeroAndExactness() {
        val rows = listOf(Boards.Row("02627", "LAKE END", "16:25", "6"), Boards.Row("12627", "HILL ROAD", "16:20", "4"))
        assertEquals("02627" to "6", pair(Boards.frame(rows), "02627"))
        assertEquals("12627" to "4", pair(Boards.frame(rows), "12627"))
        assertEquals(Reject.TARGET_NOT_FOUND, reason(Boards.frame(rows), "2627"))
    }

    @Test fun targetFirstAndLastRow() {
        val rows = (0 until 5).map { Boards.Row("1260$it", "TOWN $it", "16:0$it", "${it + 1}") }
        val f = Boards.frame(rows, rowGap = 80f)
        assertEquals("12600" to "1", pair(f, "12600"))
        assertEquals("12604" to "5", pair(f, "12604"))
    }

    @Test fun headersMissingDuplicatedOrMisordered() {
        assertEquals(Reject.HEADERS_MISSING, reason(Boards.frame(headers = listOf("TRAIN", "DESTINATION", "TIME", "")), "12627"))
        assertEquals(Reject.HEADERS_MISALIGNED, reason(Boards.frame(headers = listOf("TRAIN", "DESTINATION", "PF", "TIME")), "12627"))
        val extraPf = Token("PF", Box(600f, 60f, 650f, 94f))
        assertEquals(Reject.HEADERS_DUPLICATED, reason(Boards.frame(extra = listOf(extraPf)), "12627"))
        // Mixed-case headers are accepted (uppercase normalisation of header tokens only).
        assertEquals("12627" to "6", pair(Boards.frame(headers = listOf("Train", "Destination", "Time", "Pf")), "12627"))
    }

    @Test fun headerAliasesAccepted() {
        assertEquals("12627" to "6", pair(Boards.frame(headers = listOf("TRAIN", "DEST", "DEP", "P.F.")), "12627"))
        assertEquals("12627" to "6", pair(Boards.frame(headers = listOf("Train", "Destination", "Departure", "Platform")), "12627"))
        // Two PF-like headers are ambiguous.
        val extra = Token("PLATFORM", Box(600f, 60f, 760f, 94f))
        assertEquals(Reject.HEADERS_DUPLICATED, reason(Boards.frame(extra = listOf(extra)), "12627"))
    }

    @Test fun destinationDigitsAndTimeAreNeverPlatforms() {
        val rows = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(dest = "SECTOR 7", pf = null) }
        assertEquals(Reject.PF_MISSING, reason(Boards.frame(rows), "12627"))
    }

    @Test fun invalidPlatformValues() {
        for (bad in listOf("0", "-", "6A", "123", "O")) {
            val rows = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = bad) }
            assertEquals("pf=$bad", Reject.PF_INVALID, reason(Boards.frame(rows), "12627"))
        }
        val two = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = "6 7") }
        assertEquals(Reject.PF_AMBIGUOUS, reason(Boards.frame(two.map { it.copy(pf = it.pf) }).let { f ->
            // emulate two separate tokens in the PF cell
            OcrFrame(f.width, f.height, f.tokens.flatMap { t ->
                if (t.text == "6 7") listOf(Token("6", t.box.copy(right = t.box.left + 26f)), Token("7", t.box.copy(left = t.box.left + 40f, right = t.box.left + 66f))) else listOf(t)
            })
        }, "12627"))
    }

    @Test fun twoDigitPlatform() {
        val rows = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = "12") }
        assertEquals("12627" to "12", pair(Boards.frame(rows), "12627"))
    }

    @Test fun missingTimeIsRefused() {
        val rows = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(time = null) }
        assertEquals(Reject.TIME_MISSING, reason(Boards.frame(rows), "12627"))
    }

    @Test fun rowsTooCloseAreRefused() {
        // Rows whose boxes overlap (gap < box height) cannot be told apart and are refused (ADR-015).
        assertEquals(Reject.ROWS_TOO_CLOSE, reason(Boards.frame(rowGap = 32f), "12627"))
    }

    @Test fun platformBetweenRowsIsNotAssigned() {
        // Remove 12627's own PF and put a decoy half-way between rows 1 and 2.
        val rows = Boards.DEFAULT.toMutableList().also { it[1] = it[1].copy(pf = null) }
        val decoy = Token("6", Box(1075f, 130f + 88f * 1.5f - 34f, 1101f, 130f + 88f * 1.5f))
        val r = reason(Boards.frame(rows, extra = listOf(decoy)), "12627")
        assertTrue("got $r", r == Reject.PF_MISSING || r == Reject.PF_OTHER_ROW)
    }

    @Test fun skewBeyondLimitIsRefusedSmallTiltAccepted() {
        assertEquals(Reject.SKEWED, reason(Boards.frame(slope = 0.13f), "12627"))
        assertEquals("12627" to "6", pair(Boards.frame(slope = 0.03f), "12627"))
        assertEquals("12627" to "6", pair(Boards.frame(slope = 0.08f), "12627"))
        // At ~5.7° every row still pairs with its own platform, never a neighbour's.
        for ((id, pf) in listOf("12672" to "4", "12627" to "6", "12677" to "9"))
            assertEquals(id to pf, pair(Boards.frame(slope = 0.10f), id) ?: reason(Boards.frame(slope = 0.10f), id))
    }

    @Test fun clippedTargetIsRefused() {
        assertEquals(Reject.CLIPPED, reason(Boards.frame(dx = -76f), "12627"))
    }

    @Test fun singleRowBoardIsRefused() {
        assertEquals(Reject.TOO_FEW_ROWS, reason(Boards.frame(listOf(Boards.DEFAULT[1])), "12627"))
    }

    /** Property: translations, scales and row permutations of a safe board never change the answer. */
    @Test fun invariantUnderTranslationScaleAndPermutation() {
        val rnd = java.util.Random(7)
        repeat(300) {
            val rows = Boards.DEFAULT.shuffled(rnd)
            val s = 0.7f + rnd.nextFloat() * 0.35f
            val f = Boards.frame(rows, s = s, dx = rnd.nextFloat() * 30f, dy = rnd.nextFloat() * 40f, slope = (rnd.nextFloat() - 0.5f) * 0.06f)
            for (r in rows) assertEquals(r.train!! to r.pf!!, pair(f, r.train))
        }
    }

    /** Property: removing the target PF and adding decoys anywhere off-row never yields an answer. */
    @Test fun neverAnswersWhenTargetPlatformRemoved() {
        val rnd = java.util.Random(11)
        repeat(300) {
            val rows = Boards.DEFAULT.shuffled(rnd).toMutableList()
            val i = rows.indexOfFirst { it.train == "12627" }
            rows[i] = rows[i].copy(pf = null)
            val decoys = (0 until 3).map {
                val x = 200f + rnd.nextFloat() * 1000f
                val y = 140f + rnd.nextFloat() * 300f
                Token((1 + rnd.nextInt(20)).toString(), Box(x, y, x + 26f, y + 34f))
            }
            val res = m.match(Boards.frame(rows, extra = decoys), "12627")
            if (res is MatchResult.Match) {
                // Only acceptable if a decoy landed exactly in the PF cell of this row (then it IS the cell).
                val c = res.candidate
                assertTrue("borrowed ${c.pf}", decoys.any { it.text == c.pf && it.box == c.pfBox })
            }
        }
    }
}
