package org.rowsaathi.ocr

import android.graphics.Bitmap
import android.os.SystemClock
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import org.rowsaathi.core.Box
import org.rowsaathi.core.OcrFrame
import org.rowsaathi.core.Token
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Thin wrapper over the bundled ML Kit Latin recogniser. Element (word) boxes are returned in the
 * upright coordinate system of the input (ML Kit applies the rotation we pass in).
 */
class MlKitReader : AutoCloseable {
    private val recognizer: TextRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** Synchronous-callback style used by the camera analyzer. */
    fun process(
        image: InputImage,
        uprightWidth: Int,
        uprightHeight: Int,
        timestampNanos: Long,
        onResult: (Result<OcrFrame>) -> Unit,
    ) {
        val start = SystemClock.elapsedRealtime()
        recognizer.process(image)
            .addOnSuccessListener { text ->
                val ms = SystemClock.elapsedRealtime() - start
                onResult(Result.success(toFrame(text, uprightWidth, uprightHeight, timestampNanos, ms)))
            }
            .addOnFailureListener { e -> onResult(Result.failure(e)) }
    }

    /** Used by the strip reread and by the replay harness on still images. */
    suspend fun read(bitmap: Bitmap, timestampNanos: Long = 0L): OcrFrame =
        suspendCancellableCoroutine { cont ->
            process(InputImage.fromBitmap(bitmap, 0), bitmap.width, bitmap.height, timestampNanos) { r ->
                r.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
            }
        }

    override fun close() = recognizer.close()

    companion object {
        /** Corner points run clockwise from the top left; averages the top and bottom edges. */
        private fun slopeOf(p: Array<android.graphics.Point>?): Float? {
            if (p == null || p.size != 4) return null
            val dx = (p[1].x - p[0].x + p[2].x - p[3].x).toFloat()
            return if (dx < 8f) null else (p[1].y - p[0].y + p[2].y - p[3].y) / dx
        }

        fun toFrame(text: Text, w: Int, h: Int, ts: Long, ms: Long): OcrFrame {
            val tokens = ArrayList<Token>()
            for (block in text.textBlocks) for (line in block.lines) for (el in line.elements) {
                val r = el.boundingBox ?: continue
                val chars = el.symbols.mapNotNull { sy -> sy.boundingBox?.let { Box(it.left.toFloat(), it.top.toFloat(), it.right.toFloat(), it.bottom.toFloat()) } }
                    .takeIf { it.size == el.text.length }
                tokens += Token(el.text, Box(r.left.toFloat(), r.top.toFloat(), r.right.toFloat(), r.bottom.toFloat()), chars, slopeOf(el.cornerPoints))
            }
            return OcrFrame(w, h, org.rowsaathi.core.TokenSplit.splitAll(tokens), ts, ms)
        }
    }
}
