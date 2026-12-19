package org.rowsaathi.core

import java.io.DataInputStream
import java.io.InputStream
import kotlin.math.exp
import kotlin.math.sqrt

/** One-channel upright image: the brightest of R, G, B per pixel, so every LED colour is bright. */
class Gray(val width: Int, val height: Int, val data: ByteArray) {
    fun at(x: Int, y: Int): Int = data[y.coerceIn(0, height - 1) * width + x.coerceIn(0, width - 1)].toInt() and 255

    private fun bilinear(x: Float, y: Float): Float {
        val xi = kotlin.math.floor(x).toInt(); val yi = kotlin.math.floor(y).toInt(); val fx = x - xi; val fy = y - yi
        return (at(xi, yi) * (1 - fx) + at(xi + 1, yi) * fx) * (1 - fy) + (at(xi, yi + 1) * (1 - fx) + at(xi + 1, yi + 1) * fx) * fy
    }

    /**
     * Samples the band of height [h] centred on the line (x0,y0)→(x1,y1) into a [LedNet.H]-row strip.
     * Area-averaged when shrinking. Result is zero-mean, unit-variance, as in training.
     */
    fun strip(x0: Float, y0: Float, x1: Float, y1: Float, h: Float): LedNet.Strip {
        val k = h / LedNet.H; val w = ((x1 - x0) / k).toInt().coerceIn(8, 480); val n = kotlin.math.ceil(k).toInt().coerceIn(1, 4)
        val v = FloatArray(LedNet.H * w); val sl = (y1 - y0) / (x1 - x0)
        for (r in 0 until LedNet.H) for (c in 0 until w) {
            var s = 0f
            for (i in 0 until n) for (j in 0 until n) {
                val dx = (c + (j + .5f) / n) * k
                s += bilinear(x0 + dx - .5f, y0 + sl * dx - h / 2 + (r + (i + .5f) / n) * k - .5f)
            }
            v[r * w + c] = s / (n * n)
        }
        var m = 0f; for (a in v) m += a; m /= v.size
        var q = 0f; for (a in v) q += (a - m) * (a - m); val sd = sqrt(q / v.size) + .255f
        for (i in v.indices) v[i] = (v[i] - m) / sd
        return LedNet.Strip(w, v)
    }
}

/**
 * RowSaathi's own small reader for LED digits (about 72 k weights), trained only on generated LED text
 * (ml/synth.py, ml/train.py). It is the second, independent opinion next to ML Kit on LED boards and
 * the one that can tell a slashed 0 from an 8. Plain Kotlin, no native library.
 */
class LedNet(input: InputStream) {
    class Strip(val width: Int, val px: FloatArray) {
        /**
         * LED boards are drawn a few lines at a time, so a photo can catch some lines unlit. Such a dark
         * line across the digits turns 8 into 6 or 0 for any reader. Returns how bright the darkest line
         * inside the text is, relative to the text above and below it (1 = even, near 0 = unlit line).
         */
        fun darkestLine(): Float {
            val (t, b) = textBand(); val top = t.toInt(); val bottom = b.toInt()
            val all = px.sortedArray(); val bg = all[all.size / 2]
            val raw = FloatArray(H) { r -> px.copyOfRange(r * width, (r + 1) * width).also { it.sort() }[(width - 1) * 92 / 100] - bg }
            // Brighter of two neighbouring rows: the normal gap between two rows of dots disappears, an unlit line does not.
            val lit = FloatArray(H) { r -> maxOf(raw[r], raw[minOf(H - 1, r + 1)]) }
            var worst = 1f
            for (r in top + 3 until bottom - 3) {
                var up = 0f; for (i in maxOf(top, r - 6) until r - 1) up = maxOf(up, lit[i])
                var dn = 0f; for (i in r + 2 until minOf(bottom, r + 7)) dn = maxOf(dn, lit[i])
                worst = minOf(worst, lit[r] / maxOf(minOf(up, dn), 1e-3f))
            }
            return worst
        }

        /**
         * Rows (top, bottom) that hold the text. Digits change brightness along a row; table lines and
         * empty board do not, so the change along each pixel row separates them.
         */
        fun textBand(): Pair<Float, Float> {
            val e = FloatArray(H) { r -> var s = 0f; for (c in 1 until width) s += kotlin.math.abs(px[r * width + c] - px[r * width + c - 1]); s }
            val sm = FloatArray(H) { r -> (e[maxOf(0, r - 1)] + e[r] + e[minOf(H - 1, r + 1)]) / 3 }
            val lim = 0.45f * sm.sorted()[H * 4 / 5]
            // Longest run above the limit, allowing one dim LED line inside it.
            var best = 0 to H; var bestLen = 0; var start = -1; var miss = 0
            for (r in 0..H) {
                val on = r < H && sm[r] >= lim
                if (on) { if (start < 0) start = r; miss = 0 } else if (start >= 0 && (++miss > 1 || r == H)) {
                    val end = r - miss + 1; if (end - start > bestLen) { bestLen = end - start; best = start to end }; start = -1; miss = 0
                }
            }
            return if (bestLen < H / 3) 0f to H.toFloat() else best.first.toFloat() to best.second.toFloat()
        }
    }
    /** [conf] is the lowest per-character probability in [text]. */
    data class Reading(val text: String, val conf: Float)

    private class Conv(val inp: Int, val out: Int, val kh: Int, val kw: Int, val padH: Int, val padW: Int, val w: FloatArray, val b: FloatArray)
    private class T(val c: Int, val h: Int, val w: Int, val v: FloatArray)
    private val layers: List<Conv>

    init {
        DataInputStream(input.buffered()).use { d ->
            require(d.readInt() == 0x4C454431) { "bad LED model file" }
            layers = List(d.readInt()) {
                val i = d.readInt(); val o = d.readInt(); val kh = d.readInt(); val kw = d.readInt(); val ph = d.readInt(); val pw = d.readInt()
                Conv(i, o, kh, kw, ph, pw, FloatArray(i * o * kh * kw) { d.readFloat() }, FloatArray(o) { d.readFloat() })
            }
        }
    }

    private fun conv(x: T, l: Conv, relu: Boolean): T {
        val oh = x.h + 2 * l.padH - l.kh + 1; val ow = x.w + 2 * l.padW - l.kw + 1; val y = FloatArray(l.out * oh * ow)
        for (o in 0 until l.out) {
            val yo = o * oh * ow
            for (i in 0 until l.inp) for (a in 0 until l.kh) for (b in 0 until l.kw) {
                val k = l.w[((o * l.inp + i) * l.kh + a) * l.kw + b]
                val c0 = maxOf(0, l.padW - b); val c1 = minOf(ow, x.w + l.padW - b)
                for (r in maxOf(0, l.padH - a) until minOf(oh, x.h + l.padH - a)) {
                    val xo = (i * x.h + r + a - l.padH) * x.w + b - l.padW; val yr = yo + r * ow
                    for (c in c0 until c1) y[yr + c] += k * x.v[xo + c]
                }
            }
            val bias = l.b[o]
            for (j in yo until yo + oh * ow) { val s = y[j] + bias; y[j] = if (relu && s < 0f) 0f else s }
        }
        return T(l.out, oh, ow, y)
    }

    private fun pool(x: T, kw: Int): T {
        val h = x.h / 2; val w = x.w / kw; val y = FloatArray(x.c * h * w)
        for (c in 0 until x.c) for (r in 0 until h) for (q in 0 until w) {
            var m = -Float.MAX_VALUE
            for (a in 0 until 2) for (b in 0 until kw) m = maxOf(m, x.v[(c * x.h + 2 * r + a) * x.w + kw * q + b])
            y[(c * h + r) * w + q] = m
        }
        return T(x.c, h, w, y)
    }

    fun read(s: Strip): Reading {
        var x = T(1, H, s.width, s.px)
        for ((i, l) in layers.withIndex()) { x = conv(x, l, i < layers.size - 1); if (i < 4) x = pool(x, if (i < 2) 2 else 1) }
        val n = x.c; val sb = StringBuilder(); var conf = 1f; var prev = 0; var peak = 0f
        for (t in 0 until x.w) {
            var best = 0; for (c in 1 until n) if (x.v[c * x.w + t] > x.v[best * x.w + t]) best = c
            var z = 0f; val top = x.v[best * x.w + t]; for (c in 0 until n) z += exp(x.v[c * x.w + t] - top)
            val p = 1f / z
            if (best != prev) { if (prev != 0) conf = minOf(conf, peak); peak = 0f; if (best != 0) sb.append(CHARS[best - 1]) }
            if (best != 0) peak = maxOf(peak, p)
            prev = best
        }
        if (prev != 0) conf = minOf(conf, peak)
        return Reading(sb.toString(), if (sb.isEmpty()) 0f else conf)
    }

    companion object { const val H = 32; const val CHARS = "0123456789:AD" }
}
