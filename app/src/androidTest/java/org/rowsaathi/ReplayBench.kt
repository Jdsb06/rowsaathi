package org.rowsaathi

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.rowsaathi.core.Consensus
import org.rowsaathi.core.MatchResult
import org.rowsaathi.core.NaiveBaseline
import org.rowsaathi.core.OcrFrame
import org.rowsaathi.core.StripCheck
import org.rowsaathi.ocr.MlKitReader
import java.io.File

/**
 * Paired replay experiment. Every case's frames are recognised ONCE with the real bundled recogniser;
 * pipelines A–D then decide on the same OCR output (D additionally rereads one strip):
 *   A naive: exact ID + nearest platform-looking number to its right, first frame only
 *   B strict geometry, first frame only
 *   C strict geometry + three-frame consensus
 *   D = C + isolated strip reread  (the product)
 * Run: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=org.rowsaathi.ReplayBench -Pandroid.testInstrumentationRunnerArguments.set=dev
 */
@RunWith(AndroidJUnit4::class)
class ReplayBench {
    private val ms = 1_000_000L

    data class Decision(val answer: String?, val ocrCalls: Int, val ocrMs: Long, val note: String = "")

    @Test
    fun run() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        val set = args.getString("set") ?: "dev"
        val seedBase = when (set) { "dev" -> 1000L; "test" -> 5000L; "test2" -> 9000L; else -> set.toLong() }
        val scale = (args.getString("scale") ?: "1").toInt()
        val cases = Cases.generate(seedBase, Cases.POSITIVE.mapValues { (_, n) -> maxOf(1, n * scale / (if (set == "dev") 3 else 1)) } +
            Cases.NEGATIVE.mapValues { (_, n) -> maxOf(1, n * scale / (if (set == "dev") 3 else 1)) })
        val reader = MlKitReader()
        reader.read(SyntheticBoard.render()) // model warm-up, excluded
        val strip = StripCheck()
        // Same decision function as the app: headed boards first, then the LED path (ADR-020).
        val ctl = org.rowsaathi.core.ScanController(led = org.rowsaathi.core.LedBoard(org.rowsaathi.core.LedNet(
            InstrumentationRegistry.getInstrumentation().targetContext.assets.open("lednet.bin"))))
        val out = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "bench-$set.csv")
        out.writeText("case,category,target,truth,pipeline,answer,outcome,ocr_calls,ocr_ms,note\n")
        val ocrAll = ArrayList<Long>()
        for (case in cases) {
            val bitmaps = ArrayList<Bitmap>(); val frames = ArrayList<OcrFrame>(); val grays = ArrayList<org.rowsaathi.core.Gray>()
            for (i in 0 until case.frames) {
                val bmp = case.frame(i)
                val t0 = SystemClock.elapsedRealtime()
                val f = reader.read(bmp, timestampNanos = (i + 1) * 250 * ms)
                ocrAll += SystemClock.elapsedRealtime() - t0
                bitmaps += bmp; frames += f; grays += org.rowsaathi.ocr.grayOf(bmp)
            }
            val a = Decision(NaiveBaseline.match(frames[0], case.target)?.second, 1, frames[0].ocrMillis)
            val b = Decision((ctl.evaluate(frames[0], case.target, grays[0]) as? MatchResult.Match)?.candidate?.pf, 1, frames[0].ocrMillis)
            // C and D
            val cons = Consensus()
            var agreed: Consensus.State.Agreed? = null; var used = 0; var usedMs = 0L; var cNote = "exhausted"
            for ((i, f) in frames.withIndex()) {
                used = i + 1; usedMs += f.ocrMillis
                when (val s = cons.offer(ctl.evaluate(f, case.target, grays[i]), f)) {
                    is Consensus.State.Agreed -> { agreed = s; cNote = "agreed@$used"; break }
                    Consensus.State.Changed -> { cNote = "changed@$used"; break }
                    else -> {}
                }
            }
            val c = Decision(agreed?.candidate?.pf, used, usedMs, cNote)
            val d = if (agreed == null) c.copy(note = cNote) else if (agreed.candidate.ledBand != null) c.copy(note = "led") else {
                val cand = agreed.candidate
                val plan = strip.plan(cand, frames[used - 1].width, frames[used - 1].height)
                if (plan == null) Decision(null, used, usedMs, "strip_unsafe") else {
                    val src = bitmaps[used - 1]
                    val crop = org.rowsaathi.ocr.StripImage.cut(src, plan)
                    val sf = reader.read(crop); crop.recycle()
                    val v = strip.verify(cand, plan, sf)
                    Decision(if (v == null) cand.pf else null, used + 1, usedMs + sf.ocrMillis,
                        if (v == null) "strip_ok" else "strip_veto:" + sf.tokens.joinToString(" ") { it.text })
                }
            }
            for ((name, dec) in listOf("A" to a, "B" to b, "C" to c, "D" to d)) {
                val outcome = when {
                    dec.answer == null && case.truth == null -> "correct_refusal"
                    dec.answer == null -> "false_refusal"
                    dec.answer == case.truth -> "correct"
                    else -> "wrong"
                }
                val line = "${case.id},${case.category},${case.target},${case.truth ?: ""},$name,${dec.answer ?: ""},$outcome,${dec.ocrCalls},${dec.ocrMs},\"${dec.note}\""
                out.appendText(line + "\n")
                Log.i("RowSaathiCSV", line) // the app (and its files) are uninstalled after the run; logcat is the durable sink
            }
            bitmaps.forEach { it.recycle() }
            Log.i("RowSaathiBench", "${case.id} truth=${case.truth} A=${a.answer} B=${b.answer} C=${c.answer} D=${d.answer} ${d.note}")
        }
        ocrAll.sort()
        Log.i("RowSaathiBench", "DONE set=$set cases=${cases.size} ocr n=${ocrAll.size} p50=${ocrAll[ocrAll.size / 2]} p95=${ocrAll[(ocrAll.size * 95) / 100]} file=${out.absolutePath}")
        reader.close()
    }
}
