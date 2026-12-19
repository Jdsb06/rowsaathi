package org.rowsaathi.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import org.rowsaathi.core.StripCheck

/** Cuts the planned strip out of an upright frame: deskew, crop, upscale, neutral padding. */
object StripImage {
    fun cut(src: Bitmap, s: StripCheck.Strip): Bitmap {
        val out = Bitmap.createBitmap(s.outWidth, s.outHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        // Neutral padding: board background at the band's top edge above the train ID (inter-row gap).
        c.drawColor(src.getPixel(s.pivotX.toInt().coerceIn(0, src.width - 1), (s.top + 1).toInt().coerceIn(0, src.height - 1)))
        val m = Matrix().apply {
            setRotate(-Math.toDegrees(s.angleRad.toDouble()).toFloat(), s.pivotX, s.pivotY)
            postTranslate(0f, -s.top)
            postScale(s.scale, s.scale)
            postTranslate(0f, s.pad)
        }
        c.save()
        // Clip to the band so nothing outside the ID-derived rows can leak into the strip.
        c.clipRect(0f, s.pad, out.width.toFloat(), out.height - s.pad)
        c.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        c.restore()
        return out
    }
}

/** Brightest of R, G, B per pixel, so red, green, amber and white LEDs all come out bright. */
fun grayOf(b: Bitmap): org.rowsaathi.core.Gray {
    val w = b.width; val h = b.height; val row = IntArray(w); val out = ByteArray(w * h)
    for (y in 0 until h) {
        b.getPixels(row, 0, w, 0, y, w, 1)
        for (x in 0 until w) { val c = row[x]; out[y * w + x] = maxOf((c shr 16) and 255, (c shr 8) and 255, c and 255).toByte() }
    }
    return org.rowsaathi.core.Gray(w, h, out)
}
