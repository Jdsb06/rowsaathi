package org.rowsaathi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import java.util.Random

/** Simulates what the camera delivers: hand-shake jitter, perspective, contrast loss and blur. */
object FrameSim {
    data class Look(
        val jitterPx: Float = 4f,
        val scale: Float = 1f,
        /** Keystone: fractional horizontal inset of the top edge (camera below a raised board). */
        val keystone: Float = 0f,
        val rotateDeg: Float = 0f,
        val contrast: Float = 1f,
        val blurPasses: Int = 0,
        val noise: Int = 0,
    )

    fun camera(board: Bitmap, look: Look, rnd: Random, w: Int = 1280, h: Int = 720): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.rgb(40, 40, 44))
        val m = Matrix()
        val bw = board.width.toFloat(); val bh = board.height.toFloat()
        val k = look.keystone * bw
        m.setPolyToPoly(floatArrayOf(0f, 0f, bw, 0f, bw, bh, 0f, bh), 0, floatArrayOf(k, 0f, bw - k, 0f, bw, bh, 0f, bh), 0, 4)
        m.postScale(look.scale, look.scale, bw / 2, bh / 2)
        m.postRotate(look.rotateDeg, bw / 2, bh / 2)
        m.postTranslate((rnd.nextFloat() - 0.5f) * 2 * look.jitterPx + (w - bw) / 2, (rnd.nextFloat() - 0.5f) * 2 * look.jitterPx + (h - bh) / 2)
        val p = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        if (look.contrast != 1f) {
            val s = look.contrast; val t = (1 - s) * 128f
            p.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(s, 0f, 0f, 0f, t, 0f, s, 0f, 0f, t, 0f, 0f, s, 0f, t, 0f, 0f, 0f, 1f, 0f)))
        }
        c.drawBitmap(board, m, p)
        var res = out
        repeat(look.blurPasses) { // cheap blur: down/up sampling
            val small = Bitmap.createScaledBitmap(res, w / 3, h / 3, true)
            val back = Bitmap.createScaledBitmap(small, w, h, true)
            small.recycle(); if (res !== out) res.recycle(); res = back
        }
        if (look.noise > 0) {
            val px = IntArray(w * h); res.getPixels(px, 0, w, 0, 0, w, h)
            for (i in px.indices step 3) {
                val n = rnd.nextInt(look.noise * 2 + 1) - look.noise
                val r = ((px[i] shr 16 and 255) + n).coerceIn(0, 255)
                val g = ((px[i] shr 8 and 255) + n).coerceIn(0, 255)
                val b = ((px[i] and 255) + n).coerceIn(0, 255)
                px[i] = Color.rgb(r, g, b)
            }
            if (!res.isMutable) res = res.copy(Bitmap.Config.ARGB_8888, true)
            res.setPixels(px, 0, w, 0, 0, w, h)
        }
        if (res !== out) out.recycle()
        return res
    }
}
