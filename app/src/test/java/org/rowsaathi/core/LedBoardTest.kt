package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * LED boards drawn in pixels (slashed zeros, separate dots, no headings) plus the words ML Kit would
 * return for them, including its typical mistakes. The shipped model file does the second reading.
 */
class LedBoardTest {
    private val net = LedNet(File("src/main/assets/lednet.bin").inputStream())
    private data class R(val id: String, val name: String, val time: String, val flag: String, val pf: String?, val seenId: String = zeros(id), val seenPf: String? = pf?.let(::zeros))

    private val rows = listOf(
        R("04402", "SREL", "18:44", "A", "15"), R("12001", "TKJ", "18:59", "D", "09"), R("14208", "PADMA", "19:50", "D", "06"),
        R("04465", "DELHI", "20:00", "D", "11"), R("12226", "KAIF", "20:25", "D", "16"), R("19269", "PBR", "20:35", "A", "03"),
    )

    /** Slope of row i is [tilt] + i·[fan]: rows of a board seen from below are not parallel. */
    private fun board(rows: List<R>, tilt: Float = 0f, fan: Float = 0f, gap: Float = 84f, unlit: Int = -1): Pair<OcrFrame, Gray> {
        val w = 1600; val h = 900; val px = ByteArray(w * h) { 25 }; val toks = ArrayList<Token>(); val dot = 4.6f
        rows.forEachIndexed { i, r ->
            val y0 = 190f + i * gap; val s = tilt + fan * i
            fun draw(text: String, seen: String?, x0: Float) {
                var x = x0
                for (ch in text) {
                    val g = FONT.getValue(ch)
                    for (ry in g.indices) for (cx in g[ry].indices) if (g[ry][cx] == '1') for (a in 0..1) for (b in 0..1) if (2 * ry + a != unlit) {
                        val px0 = x + (2 * cx + b) * dot; val py = y0 + s * (px0 - 200f) + (2 * ry + a - 7) * dot
                        for (yy in (py - 1.6f).toInt()..(py + 1.6f).toInt()) for (xx in (px0 - 1.6f).toInt()..(px0 + 1.6f).toInt()) if (xx in 0 until w && yy in 0 until h) px[yy * w + xx] = 235.toByte()
                    }
                    x += (g[0].length + 1) * 2 * dot
                }
                if (seen != null) { val c = y0 + s * ((x0 + x) / 2 - 200f); val e = kotlin.math.abs(s) * (x - x0) / 2; toks += Token(seen, Box(x0, c - 36f - e, x - 2 * dot, c + 36f + e)) }
            }
            draw(r.id, r.seenId, 100f); draw(r.name.filter { it in FONT }, null, 420f)
            // The name is only a locator, so its pixels do not matter; give ML Kit two words for it.
            fun word(t: String, a: Float, b: Float) { val c = y0 + s * ((a + b) / 2 - 200f); toks += Token(t, Box(a, c - 34f, b, c + 34f)) }
            word(r.name, 420f, 620f); word("EXP", 650f, 790f); word("SPL", 820f, 960f)
            draw(r.time, zeros(r.time), 1000f); draw(r.flag, r.flag, 1280f); r.pf?.let { draw(it, r.seenPf, 1370f) }
        }
        return OcrFrame(w, h, toks, 1L) to Gray(w, h, px)
    }

    private fun read(b: Pair<OcrFrame, Gray>, id: String): String? = (LedBoard(net).match(b.first, id, b.second) as? MatchResult.Match)?.candidate?.pf

    @Test fun readsSlashedZeroBoardWithoutHeadings() = rows.forEach { assertEquals(it.id, it.pf!!.trimStart('0'), read(board(rows), it.id)) }

    @Test fun neverAnswersFromAnotherRowAtAnyTilt() {
        var right = 0; var n = 0
        for (t in -14..14 step 2) for (f in -2..2) for (r in rows) {
            val v = read(board(rows, t / 100f, f / 100f), r.id); n++
            if (v != null) { assertEquals("tilt $t fan $f ${r.id}", r.pf!!.trimStart('0'), v); right++ }
        }
        println("tilted LED boards: $right of $n read, 0 wrong"); assertTrue(right > n / 2)
    }

    @Test fun lookAlikeThatIsNotOnTheBoardIsNotFound() {
        // ML Kit returns the same text for a slashed 0 and an 8, so only the pixels can tell these apart.
        for ((onBoard, typed) in listOf("12801" to "12001", "04482" to "04402", "12001" to "12801", "14288" to "14208")) {
            val b = board(rows.map { if (it.id[0] == onBoard[0] && it.id[1] == onBoard[1] && it.id[4] == onBoard[4]) it.copy(id = onBoard, seenId = zeros(onBoard)) else it })
            assertNull("$typed typed, $onBoard shown", read(b, typed))
        }
    }

    @Test fun missingPlatformIsRefused() = assertNull(read(board(rows.map { if (it.id == "14208") it.copy(pf = null, seenPf = null) else it }), "14208"))

    @Test fun readersMustAgreeOnThePlatform() {
        // Seen on real photos: ML Kit read 08 as 06, 15 as 13, and lost a digit of 11.
        for ((pf, seen) in listOf("08" to "06", "15" to "13", "11" to "1", "06" to "05"))
            assertNull("$pf seen as $seen", read(board(rows.map { if (it.id == "12226") it.copy(pf = pf, seenPf = seen) else it }), "12226"))
    }

    @Test fun unlitLineNeverTurnsIntoAnotherPlatform() {
        // Real case (New Delhi photo): an unlit line made both readers see 08 as 06.
        val b = rows.map { if (it.id == "12226") it.copy(pf = "08", seenPf = "06") else it }
        for (line in 0..13) assertNull("line $line", read(board(b, unlit = line), "12226"))
        for (line in 0..13) for (r in rows) read(board(rows, unlit = line), r.id)?.let { assertEquals("line $line ${r.id}", r.pf!!.trimStart('0'), it) }
    }

    @Test fun platformTenAndEighteenAreToldApart() = listOf("10", "18").forEach { pf ->
        assertEquals(pf, read(board(rows.map { if (it.id == "12226") it.copy(pf = pf, seenPf = "18") else it }), "12226"))
    }

    @Test fun sameTrainOnTwoRowsIsRefused() = assertNull(read(board(rows + R("12226", "KAIF", "21:10", "A", "07")), "12226"))

    @Test fun textRules() {
        assertTrue(LedBoard.plausible("84482", "04402")); assertTrue(LedBoard.plausible("4482", "04402")); assertFalse(LedBoard.plausible("12672", "12627"))
        assertTrue(LedBoard.samePlatform("86", "06")); assertFalse(LedBoard.samePlatform("06", "08")); assertFalse(LedBoard.samePlatform("1", "11"))
    }

    companion object {
        fun zeros(s: String) = s.replace('0', '8')
        val FONT = mapOf(
            '0' to "01110 10001 11001 10101 10011 10001 01110", '1' to "00100 01100 00100 00100 00100 00100 01110", '2' to "01110 10001 00001 00110 01000 10000 11111",
            '3' to "01110 10001 00001 00110 00001 10001 01110", '4' to "00010 00110 01010 10010 11111 00010 00010", '5' to "11111 10000 11110 00001 00001 10001 01110",
            '6' to "00110 01000 10000 11110 10001 10001 01110", '7' to "11111 00001 00010 00100 00100 00100 00100", '8' to "01110 10001 10001 01110 10001 10001 01110",
            '9' to "01110 10001 10001 01111 00001 00010 01100", 'A' to "01110 10001 10001 11111 10001 10001 10001", 'D' to "11110 10001 10001 10001 10001 10001 11110", ':' to "0 0 1 0 1 0 0",
        ).mapValues { it.value.split(' ') }
    }
}
