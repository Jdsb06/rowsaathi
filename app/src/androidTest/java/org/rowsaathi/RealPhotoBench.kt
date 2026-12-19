package org.rowsaathi

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import org.rowsaathi.ocr.LedPrep
import org.rowsaathi.ocr.StripImage
import java.io.File
import java.util.Random

/**
 * Real photographs of Indian station boards (Wikimedia Commons, licences in docs/ATTRIBUTION.md),
 * copied to <app filesDir>/real/ (bench/push_real.sh) with truth.csv (image,train,pf; pf "-" = not legible, must refuse).
 * Each photo is placed in a 1280×720 camera frame with small jitter, three frames per scan, then the
 * full pipeline (D) and the single-frame matcher (B) decide. Not part of the synthetic experiment.
 */
@RunWith(AndroidJUnit4::class)
class RealPhotoBench {
    @Test fun run() = runBlocking {
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "real")
        val truth = File(dir, "truth.csv").readLines().drop(1).filter { it.isNotBlank() }.map { it.split(",") }
        val reader = MlKitReader(); val matcher = PairMatcher(); val strip = StripCheck()
        val out = File(dir, "real-results.csv"); out.writeText("image,train,truth,B,D,why\n")
        val cache = HashMap<String, Bitmap>()
        // Frame size the board is fitted into; default 1280×720, override with -e fw / -e fh.
        val args = InstrumentationRegistry.getArguments()
        val fw = args.getString("fw")?.toFloat() ?: 1280f; val fh = args.getString("fh")?.toFloat() ?: 720f
        val pre = args.getString("pre") ?: "none"; val blurR = args.getString("blur")?.toInt() ?: 1
        fun prep(b: Bitmap): Bitmap = if (pre == "led") LedPrep.apply(b, blurR) else b
        for ((img, train, pf) in truth) {
            val board = cache.getOrPut(img) {
                // Fit the photo inside the 1280×720 analysis frame, as if the user framed the board.
                val raw = BitmapFactory.decodeFile(File(dir, img).path)
                val k = minOf(fw / raw.width, fh / raw.height)
                Bitmap.createScaledBitmap(raw, (raw.width * k).toInt(), (raw.height * k).toInt(), true).also { if (it !== raw) raw.recycle() }
            }
            val rnd = Random((img + train).hashCode().toLong())
            val cons = Consensus(); var agreed: Consensus.State.Agreed? = null; var agreedBmp: Bitmap? = null
            var b: String? = null; var why = ""; val frames = ArrayList<Bitmap>()
            for (i in 0 until 6) {
                val f0 = FrameSim.camera(board, FrameSim.Look(jitterPx = 3f, scale = 0.96f), Random(rnd.nextLong()), board.width + 24, board.height + 24); frames += f0
                val f = reader.read(prep(f0), timestampNanos = (i + 1) * 250_000_000L)
                if (i == 0) Log.i("RowSaathiReal", "$img tokens: " + f.tokens.joinToString(" | ") { "${it.text}@${it.box.left.toInt()},${it.box.top.toInt()},${it.box.right.toInt()},${it.box.bottom.toInt()}" })
                val m = matcher.match(f, train)
                if (i == 0) b = (m as? MatchResult.Match)?.candidate?.pf
                if (m is MatchResult.NoMatch) why = m.reason.name
                val s = cons.offer(m, f)
                if (s is Consensus.State.Agreed) { agreed = s; agreedBmp = f0; break }
                if (s is Consensus.State.Changed) { why = "CHANGED"; break }
            }
            var d: String? = null
            agreed?.let { a ->
                val p = strip.plan(a.candidate, agreedBmp!!.width, agreedBmp!!.height)
                if (p == null) why = "strip:" + strip.lastPlanWhy else {
                    val crop = StripImage.cut(agreedBmp!!, p)
                    val r = strip.verify(a.candidate, p, reader.read(prep(crop))); crop.recycle()
                    if (r == null) d = a.candidate.pf else why = "strip:" + r.name
                }
            }
            frames.forEach { it.recycle() }
            val line = "$img,$train,$pf,${b ?: ""},${d ?: ""},${why.replace(",", ";")}"
            out.appendText(line + "\n"); Log.i("RowSaathiReal", line)
        }
        reader.close()
    }
}
