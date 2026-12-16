package org.rowsaathi

import android.graphics.Bitmap
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.rowsaathi.core.Consensus
import org.rowsaathi.core.MatchResult
import org.rowsaathi.core.PairMatcher
import org.rowsaathi.core.StripCheck
import org.rowsaathi.ocr.MlKitReader
import org.rowsaathi.ocr.StripImage
import java.io.File
import java.util.Random

/**
 * Operating envelope of the full pipeline (D) on clear boards: how small can digits get and how much
 * tilt is tolerated before the app stops answering, and does it ever answer wrongly at the edges?
 * Digit height is reported in pixels of the 1280×720 analysis frame.
 */
@RunWith(AndroidJUnit4::class)
class SweepBench {
    @Test fun sweep() = runBlocking {
        val reader = MlKitReader(); reader.read(SyntheticBoard.render())
        val matcher = PairMatcher(); val strip = StripCheck()
        val out = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "sweep.csv")
        out.writeText("axis,value,trial,truth,answer,outcome,digit_px,why\n")
        val sizes = listOf(12f, 14f, 15f, 16f, 17f, 18f, 20f, 24f, 28f, 36f)
        val tilts = listOf(0f, 1f, 2f, 2.5f, 3f, 4f, 5f, 7f)
        val trials = 10
        suspend fun runCase(axis: String, value: Float, k: Int, textPx: Float, deg: Float) {
            val rnd = Random((axis.hashCode() * 1000 + value * 10 + k).toLong())
            val base = 10000 + rnd.nextInt(80000)
            val rows = (0 until 4).map { i -> SyntheticBoard.Row((base + i * 7 + rnd.nextInt(5)).toString(), listOf("HILL ROAD", "LAKE END", "WEST PARK", "SUN BAY")[i], "1${i}:${10 + i * 5}", (1 + rnd.nextInt(16)).toString()) }
                .distinctBy { it.train }
            val t = rows[rnd.nextInt(rows.size)]
            val style = SyntheticBoard.Style(textPx = textPx, mono = rnd.nextBoolean())
            var lastWhy = ""; val cons = Consensus(); var agreed: Consensus.State.Agreed? = null; var agreedBmp: Bitmap? = null
            val bmps = ArrayList<Bitmap>()
            for (i in 0 until 6) {
                val board = SyntheticBoard.render(rows, style = style)
                val f0 = FrameSim.camera(board, FrameSim.Look(jitterPx = 3f, rotateDeg = deg, scale = 0.95f), Random(rnd.nextLong())); board.recycle()
                bmps += f0
                val f = reader.read(f0, timestampNanos = (i + 1) * 250_000_000L)
                val m = matcher.match(f, t.train); if (m is MatchResult.NoMatch) lastWhy = m.reason.name
                val s = cons.offer(m, f)
                if (s is Consensus.State.Agreed) { agreed = s; agreedBmp = f0; break }
                if (s is Consensus.State.Changed) break
            }
            var answer: String? = null; var why = lastWhy
            agreed?.let { a ->
                why = "strip:unsafe"; strip.plan(a.candidate, 1280, 720)?.let { p -> why = ""
                    val crop = StripImage.cut(agreedBmp!!, p)
                    val r = strip.verify(a.candidate, p, reader.read(crop)); if (r == null) answer = a.candidate.pf else why = "strip:" + r.name
                    crop.recycle()
                }
            }
            bmps.forEach { it.recycle() }
            val outcome = when (answer) { null -> "refused"; t.pf -> "correct"; else -> "wrong" }
            // Cap height of digits ≈ 0.72 × textPx, scaled by the 0.95 camera framing.
            out.appendText("$axis,$value,$k,${t.pf},${answer ?: ""},$outcome,${"%.1f".format(textPx * 0.72f * 0.95f)},$why\n")
        }
        for (s in sizes) for (k in 0 until trials) runCase("text_px", s, k, s, 0f)
        for (d in tilts) for (k in 0 until trials) runCase("tilt_deg", d, k, 34f, d)
        Log.i("RowSaathiBench", "SWEEP DONE ${out.absolutePath}")
        reader.close()
    }
}
