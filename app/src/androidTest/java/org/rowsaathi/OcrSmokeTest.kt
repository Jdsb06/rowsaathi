package org.rowsaathi

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.rowsaathi.ocr.MlKitReader

/** Milestone-1 gate: bundled OCR runs on device/emulator and returns the board's words with boxes. */
@RunWith(AndroidJUnit4::class)
class OcrSmokeTest {
    @Test
    fun bundledOcrReadsSyntheticBoard() = runBlocking {
        val reader = MlKitReader()
        val bmp = SyntheticBoard.render()
        reader.read(bmp) // warm-up (model init)
        val times = ArrayList<Long>()
        var last = reader.read(bmp)
        repeat(20) { val f = reader.read(bmp); times += f.ocrMillis; last = f }
        val words = last.tokens.map { it.text }
        times.sort()
        Log.i("RowSaathiBench", "tokens=$words")
        Log.i("RowSaathiBench", "warm OCR 1280x720 n=${times.size} p50=${times[times.size / 2]}ms p95=${times[(times.size * 95) / 100 - 1]}ms max=${times.last()}ms")
        for (w in listOf("TRAIN", "PF", "12672", "12627", "12677", "16:25", "6")) assertTrue("missing $w in $words", w in words)
        reader.close()
    }
}
