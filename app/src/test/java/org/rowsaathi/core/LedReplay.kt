package org.rowsaathi.core

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Full LED path on recorded frames (recogniser words + pixels), on the JVM. Needs LED_REPLAY=<dir> with
 * dump.txt and f<i>.gray (bench/led_replay.sh makes them); skipped otherwise, because the photos are not in the repo.
 */
class LedReplay {
    @Test fun replay() {
        val dirs = System.getenv("LED_REPLAY").orEmpty(); assumeTrue(dirs.isNotEmpty())
        val net = LedNet(File("src/main/assets/lednet.bin").inputStream())
        val truth = File(System.getenv("LED_TRUTH")).readLines().drop(1).filter { it.isNotBlank() }.map { it.split(',') }
        // Numbers that are on no board, plus look-alikes of ones that are: any answer for them is wrong.
        val absent = listOf("12627", "12001", "04482", "14288", "84402", "12238", "12468", "20887", "12550", "18402", "13287", "22477", "12312", "04851", "14833")
        var wrong = 0
        for (dir in dirs.split(':')) {
            val one = sortedMapOf<String, IntArray>(); val scan = sortedMapOf<String, IntArray>(); val whys = HashMap<String, Int>(); var t = 0L; var calls = 0
            val lines = File(dir, "dump.txt").readLines()
            for ((key, group) in lines.groupBy { l -> l.substringBefore('\t').split('|').let { it[0] + " " + it[1] + "x" + it[2] } }) {
                val img = key.substringBefore(' ')
                val frames = group.map { l ->
                    val p = l.split('\t'); val h = p[0].split('|'); val w = h[1].toInt(); val hh = h[2].toInt()
                    val toks = p.drop(1).map { s ->
                        val z = s.lastIndexOf('@'); val a = s.lastIndexOf('@', z - 1); val b = s.lastIndexOf('@', a - 1)
                        fun box(q: String) = q.split(',').map { it.toFloat() }.let { Box(it[0], it[1], it[2], it[3]) }
                        Token(s.substring(0, b), box(s.substring(b + 1, a)), s.substring(a + 1, z).takeIf { it.isNotEmpty() }?.split(';')?.map(::box), s.substring(z + 1).toFloatOrNull())
                    }
                    OcrFrame(w, hh, toks, (h[3].toLong() + 1) * 250_000_000L) to Gray(w, hh, File(dir, "f${h[3]}.gray").readBytes())
                }
                val onBoard = truth.filter { it[0] == img }
                for ((target, pf) in onBoard.map { it[1] to it[2] } + absent.filter { a -> onBoard.none { it[1] == a } }.map { it to "-" }) {
                    val led = LedBoard(net)
                    System.getenv("LED_STRIPS")?.let { d -> if (pf != "-") led.onStrip = { s, r -> File(d, "${img.take(2)}_${target}_${frames[0].first.width}_${System.nanoTime()}_${r.text.replace(':', '.')}_${(r.conf * 100).toInt()}.f32").writeBytes(java.nio.ByteBuffer.allocate(s.px.size * 4).also { b -> s.px.forEach(b::putFloat) }.array()) } }
                    val ctl = ScanController(led = led); val strictOnly = System.getenv("LED_OFF") != null; val c = Consensus(); var agreed: String? = null; var done = false
                    for ((f, g) in frames) {
                        val t0 = System.nanoTime(); val r = if (strictOnly) ctl.evaluate(f, target, null) else ctl.evaluate(f, target, g); t += System.nanoTime() - t0; calls++
                        val v = (r as? MatchResult.Match)?.candidate?.pf
                        val k = if (v == null) 2 else if (v == pf) 0 else 1
                        one.getOrPut(key + if (pf == "-") " ABSENT" else "") { IntArray(3) }[k]++
                        if (k == 1) println("  frame WRONG $key $target said $v truth $pf")
                        if (pf != "-" && v == null) whys.merge(img.take(2) + " " + led.why.replace(Regex("[0-9.]+ (px|of).*"), "").take(70), 1, Int::plus)
                        if (!done) when (val s = c.offer(r, f)) { is Consensus.State.Agreed -> { agreed = s.candidate.pf; done = true }; Consensus.State.Changed -> done = true; else -> {} }
                    }
                    val k = if (agreed == null) 2 else if (agreed == pf) 0 else 1
                    scan.getOrPut(key + if (pf == "-") " ABSENT" else "") { IntArray(3) }[k]++
                    if (k == 1) { wrong++; println("SCAN WRONG $key $target said $agreed truth $pf") }
                }
            }
            println("== $dir  frames ${lines.size}  ${t / 1_000_000 / maxOf(1, calls)} ms per match")
            for (k in one.keys) println("%-38s frame right %3d wrong %2d refused %3d | scan right %2d wrong %2d refused %2d".format(k, *one[k]!!.toTypedArray(), *scan[k]!!.toTypedArray()))
            whys.entries.sortedByDescending { it.value }.take(System.getenv("LED_WHY")?.toInt() ?: 14).forEach { println("   ${it.value}  ${it.key}") }
        }
        assertEquals("wrong platform on a real board", 0, wrong)
    }
}
