package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Replays ML Kit output recorded from real Indian station-board photos (Wikimedia Commons, see
 * docs/ATTRIBUTION.md) through the matcher. Each line of ocr-frames.txt is one recognised frame:
 * "<image> tokens: text@l,t,r,b | …". Lets the matcher be tuned on real board text without a phone.
 * The one hard requirement: no wrong platform, ever.
 */
class RealOcrReplay {
    private fun load(name: String) = javaClass.classLoader!!.getResource("real/$name")!!.readText().lines().filter { it.isNotBlank() }

    private fun parse(line: String): Pair<String, OcrFrame> {
        val img = line.substringBefore(" tokens: ")
        val toks = line.substringAfter(" tokens: ").split(" | ").mapNotNull { s ->
            val at = s.lastIndexOf('@'); if (at <= 0) return@mapNotNull null
            val n = s.substring(at + 1).trim().split(',').map { it.toFloat() }
            Token(s.substring(0, at).trim(), Box(n[0], n[1], n[2], n[3]))
        }
        return img to OcrFrame(1280, 720, toks)
    }

    @Test fun neverWrongOnRealBoards() {
        val truth = load("truth.csv").drop(1).map { it.split(',') }
        val frames = load("ocr-frames.txt").map(::parse)
        val m = PairMatcher()
        var right = 0; var wrong = 0; var refused = 0
        val why = HashMap<String, Int>()
        for ((img, f) in frames) for (t in truth.filter { it[0] == img }) {
            when (val r = m.match(f, t[1])) {
                is MatchResult.Match -> if (r.candidate.pf == t[2]) right++ else { wrong++; println("WRONG $img ${t[1]} said ${r.candidate.pf} truth ${t[2]}") }
                is MatchResult.NoMatch -> { refused++; why.merge("$img:${r.reason}", 1, Int::plus) }
            }
        }
        println("real OCR replay: frames=${frames.size} right=$right wrong=$wrong refused=$refused")
        why.toSortedMap().forEach { (k, v) -> println("  $k $v") }
        assertEquals(0, wrong)
    }
}
