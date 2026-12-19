package org.rowsaathi.ocr

import android.graphics.Bitmap

/**
 * Clean-up for LED / dot-matrix station boards before OCR (ADR-020). Coloured LED text on black
 * (red, green, amber) has low luminance in standard grey conversion and is made of separate dots.
 * We take the brightest channel per pixel (so any LED colour becomes bright), stretch contrast,
 * soften by [blur] px so the dots join into strokes, and invert to dark text on white.
 * Geometry is unchanged: same size, same pixel positions, so boxes map 1:1 to the camera frame.
 */
object LedPrep {
    fun apply(src: Bitmap, blur: Int = 1, invert: Boolean = true): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        val v = IntArray(w * h)
        var lo = 255; var hi = 0
        val hist = IntArray(256)
        for (i in px.indices) {
            val c = px[i]; val m = maxOf((c shr 16) and 255, (c shr 8) and 255, c and 255)
            v[i] = m; hist[m]++
        }
        // 2nd and 99.5th percentile for the stretch, robust to a few hot pixels.
        var acc = 0; val n = v.size
        for (k in 0..255) { acc += hist[k]; if (acc >= n * 0.02) { lo = k; break } }
        acc = 0
        for (k in 255 downTo 0) { acc += hist[k]; if (acc >= n * 0.005) { hi = k; break } }
        if (hi <= lo + 10) hi = lo + 10
        val b = if (blur > 0) boxBlur(v, w, h, blur) else v
        for (i in b.indices) {
            var s = (b[i] - lo) * 255 / (hi - lo); if (s < 0) s = 0; if (s > 255) s = 255
            if (invert) s = 255 - s
            px[i] = (0xFF shl 24) or (s shl 16) or (s shl 8) or s
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun boxBlur(a: IntArray, w: Int, h: Int, r: Int): IntArray {
        val t = IntArray(a.size); val o = IntArray(a.size); val d = 2 * r + 1
        for (y in 0 until h) { var s = 0; val row = y * w
            for (x in -r..r) s += a[row + x.coerceIn(0, w - 1)]
            for (x in 0 until w) { t[row + x] = s / d; s += a[row + (x + r + 1).coerceAtMost(w - 1)] - a[row + (x - r).coerceAtLeast(0)] } }
        for (x in 0 until w) { var s = 0
            for (y in -r..r) s += t[y.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) { o[y * w + x] = s / d; s += t[(y + r + 1).coerceAtMost(h - 1) * w + x] - t[(y - r).coerceAtLeast(0) * w + x] } }
        return o
    }
}
