package org.rowsaathi.core

/** Builds OCR frames as ML Kit would report them for a synthetic board (pure test helper). */
object Boards {
    data class Row(val train: String?, val dest: String, val time: String?, val pf: String?)

    val DEFAULT = listOf(
        Row("12672", "HILL ROAD", "16:20", "4"),
        Row("12627", "LAKE END", "16:25", "6"),
        Row("12677", "WEST PARK", "16:30", "9"),
    )

    /**
     * @param slope tilt dy/dx applied to every token; @param dx,dy translation; @param s scale.
     */
    fun frame(
        rows: List<Row> = DEFAULT,
        headers: List<String> = listOf("TRAIN", "DESTINATION", "TIME", "PF"),
        w: Int = 1280, h: Int = 720,
        s: Float = 1f, dx: Float = 0f, dy: Float = 0f, slope: Float = 0f,
        rowGap: Float = 88f, charW: Float = 26f, textH: Float = 34f,
        extra: List<Token> = emptyList(),
        ts: Long = 0L,
    ): OcrFrame {
        val cols = floatArrayOf(77f, 333f, 845f, 1075f)
        val top = 130f
        val out = ArrayList<Token>()
        fun put(text: String, x: Float, y: Float) {
            val bx = Box(x, y - textH, x + charW * text.length, y)
            val tilt = slope * (bx.centerX - 640f)
            out += Token(text, Box(bx.left * s + dx, (bx.top + tilt) * s + dy, bx.right * s + dx, (bx.bottom + tilt) * s + dy))
        }
        headers.forEachIndexed { i, t -> if (t.isNotEmpty()) put(t, cols[i], top) }
        rows.forEachIndexed { r, row ->
            val y = top + rowGap * (r + 1)
            row.train?.let { put(it, cols[0], y) }
            var x = cols[1]
            for (word in row.dest.split(" ")) { put(word, x, y); x += charW * (word.length + 1) }
            row.time?.let { put(it, cols[2], y) }
            row.pf?.let { put(it, cols[3], y) }
        }
        return OcrFrame(w, h, out + extra, ts)
    }
}
