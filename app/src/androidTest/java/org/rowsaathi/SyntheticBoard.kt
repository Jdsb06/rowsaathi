package org.rowsaathi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/** Renders an original, fictional departures board (test-only; never shipped in the APK). */
object SyntheticBoard {
    data class Row(val train: String, val destination: String, val time: String, val pf: String?)

    val DEFAULT_ROWS = listOf(
        Row("12672", "HILL ROAD", "16:20", "4"),
        Row("12627", "LAKE END", "16:25", "6"),
        Row("12677", "WEST PARK", "16:30", "9"),
    )

    data class Style(
        val textPx: Float = 44f,
        val rowGapFactor: Float = 2.0f,
        val bg: Int = Color.rgb(12, 18, 30),
        val fg: Int = Color.WHITE,
        val head: Int = Color.rgb(255, 210, 102),
        val mono: Boolean = true,
        val cols: FloatArray = floatArrayOf(0.06f, 0.26f, 0.66f, 0.84f),
        val top: Float = 0.18f,
        val headers: List<String> = listOf("TRAIN", "DESTINATION", "TIME", "PF"),
    )

    data class Extras(
        /** Draw a matte mask over the PF cell of this train (physical paper cover). */
        val coverPfOf: String? = null,
        /** Mask the last N digits of this train's ID. */
        val coverIdOf: String? = null,
        val coverIdDigits: Int = 2,
        /** Free text drawn at fractional positions (decoys). */
        val decoys: List<Triple<String, Float, Float>> = emptyList(),
        /** Rows (by index) rendered dark, emulating an LED refresh/flicker frame. */
        val darkRows: Set<Int> = emptySet(),
    )

    fun render(
        rows: List<Row> = DEFAULT_ROWS,
        width: Int = 1280, height: Int = 720,
        style: Style = Style(),
        extras: Extras = Extras(),
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(style.bg)
        val tp = style.textPx
        val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.head; textSize = tp; typeface = Typeface.DEFAULT_BOLD }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.fg; textSize = tp; typeface = if (style.mono) Typeface.MONOSPACE else Typeface.DEFAULT_BOLD
        }
        val mask = Paint().apply { color = Color.rgb(120, 110, 95) }
        val cols = style.cols.map { it * width }
        val top = height * style.top
        val gap = tp * style.rowGapFactor
        style.headers.forEachIndexed { i, h -> if (h.isNotEmpty()) c.drawText(h, cols[i], top, head) }
        rows.forEachIndexed { r, row ->
            if (r in extras.darkRows) return@forEachIndexed
            val y = top + gap * (r + 1)
            c.drawText(row.train, cols[0], y, body)
            c.drawText(row.destination, cols[1], y, body)
            c.drawText(row.time, cols[2], y, body)
            row.pf?.let { c.drawText(it, cols[3], y, body) }
            if (row.train == extras.coverPfOf) c.drawRect(cols[3] - 8f, y - tp * 1.0f, width - 10f, y + tp * 0.3f, mask)
            if (row.train == extras.coverIdOf) {
                val w = body.measureText(row.train)
                val from = cols[0] + w * (5 - extras.coverIdDigits) / 5f
                c.drawRect(from, y - tp * 1.0f, cols[0] + w + 6f, y + tp * 0.3f, mask)
            }
        }
        for ((t, fx, fy) in extras.decoys) c.drawText(t, fx * width, fy * height, body)
        return bmp
    }
}
