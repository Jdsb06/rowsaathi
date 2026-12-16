package org.rowsaathi

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/** Renders an original, fictional departures board (test-only; never shipped). */
object SyntheticBoard {
    data class Row(val train: String, val destination: String, val time: String, val pf: String?)

    val DEFAULT_ROWS = listOf(
        Row("12672", "HILL ROAD", "16:20", "4"),
        Row("12627", "LAKE END", "16:25", "6"),
        Row("12677", "WEST PARK", "16:30", "9"),
    )

    fun render(rows: List<Row> = DEFAULT_ROWS, width: Int = 1280, height: Int = 720, textPx: Float = 44f): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(12, 18, 30))
        val head = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 210, 102); textSize = textPx; typeface = Typeface.DEFAULT_BOLD }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = textPx; typeface = Typeface.MONOSPACE }
        val cols = floatArrayOf(0.06f, 0.26f, 0.66f, 0.84f).map { it * width }
        val top = height * 0.18f
        val gap = textPx * 2.0f
        listOf("TRAIN", "DESTINATION", "TIME", "PF").forEachIndexed { i, h -> c.drawText(h, cols[i], top, head) }
        rows.forEachIndexed { r, row ->
            val y = top + gap * (r + 1)
            c.drawText(row.train, cols[0], y, body)
            c.drawText(row.destination, cols[1], y, body)
            c.drawText(row.time, cols[2], y, body)
            row.pf?.let { c.drawText(it, cols[3], y, body) }
        }
        return bmp
    }
}
