package org.rowsaathi

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.rowsaathi.ocr.MlKitReader
import java.io.File
import java.util.Random

/**
 * Records recogniser output for the photos in <filesDir>/real so the matcher can be developed and
 * regression-tested on the JVM. One line per frame: "img|w|h|i<TAB>text@l,t,r,b@c1l,c1t,c1r,c1b;…@slope<TAB>…"; frame i is saved as f<i>.jpg.
 */
@RunWith(AndroidJUnit4::class)
class OcrDump {
    @Test fun run() = runBlocking {
        val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "real")
        val args = InstrumentationRegistry.getArguments()
        val n = args.getString("n")?.toInt() ?: 6
        val seed = args.getString("seed")?.toLong() ?: 1L
        val sizes = (args.getString("sizes") ?: "1280x720,1920x1080,1080x1920").split(",").map { s -> s.split("x").let { it[0].toInt() to it[1].toInt() } }
        val reader = MlKitReader(); var idx = 0
        File(dir, "dump.txt").bufferedWriter().use { out ->
            for (img in dir.listFiles { f -> f.name.startsWith("r") && f.name.endsWith(".jpg") }!!.sorted()) {
                val raw = BitmapFactory.decodeFile(img.path)
                for ((w, h) in sizes) {
                    val k = minOf(w.toFloat() / raw.width, h.toFloat() / raw.height)
                    val board = Bitmap.createScaledBitmap(raw, (raw.width * k).toInt(), (raw.height * k).toInt(), true)
                    val rnd = Random(seed * 31 + img.name.hashCode() + w)
                    repeat(n) {
                        val f0 = FrameSim.camera(board, FrameSim.Look(jitterPx = 3f, scale = 0.94f + 0.03f * rnd.nextFloat(), rotateDeg = (rnd.nextFloat() - 0.5f) * 2f), rnd, w, h)
                        val f = reader.read(f0)
                        File(dir, "f$idx.jpg").outputStream().use { f0.compress(Bitmap.CompressFormat.JPEG, 95, it) }; f0.recycle()
                        out.write("${img.name}|$w|$h|${idx++}")
                        for (t in f.tokens) {
                            fun s(b: org.rowsaathi.core.Box) = "${b.left.toInt()},${b.top.toInt()},${b.right.toInt()},${b.bottom.toInt()}"
                            out.write("\t${t.text}@${s(t.box)}@${t.chars?.joinToString(";") { s(it) } ?: ""}@${t.slope ?: ""}")
                        }
                        out.write("\n")
                    }
                    if (board !== raw) board.recycle()
                }
                raw.recycle()
            }
        }
        reader.close()
    }
}
