package org.rowsaathi.core

/** Axis-aligned box in upright image pixel coordinates. Pure Kotlin, no Android types. */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun intersects(o: Box): Boolean = left < o.right && o.left < right && top < o.bottom && o.top < bottom
    fun contains(o: Box): Boolean = o.left >= left && o.right <= right && o.top >= top && o.bottom <= bottom
    fun offset(dx: Float, dy: Float) = Box(left + dx, top + dy, right + dx, bottom + dy)
}

/**
 * One recognised element (word-level) with its box. Text is kept exactly as recognised.
 * [chars] holds one box per character when the recogniser provides them (used only to split
 * merged cells, see [TokenSplit]); null otherwise.
 */
data class Token(
    val text: String, val box: Box, val chars: List<Box>? = null,
    /** dy/dx of the word's own baseline from the recogniser's corner points, when it gives them. */
    val slope: Float? = null,
)

/** Recogniser output for one upright image. */
data class OcrFrame(
    val width: Int,
    val height: Int,
    val tokens: List<Token>,
    /** Monotonic capture timestamp in nanoseconds (0 for still images). */
    val timestampNanos: Long = 0L,
    /** Wall time the recogniser call took, in milliseconds. */
    val ocrMillis: Long = 0L,
)
