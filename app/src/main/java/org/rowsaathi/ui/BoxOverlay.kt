package org.rowsaathi.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import org.rowsaathi.core.Box

/**
 * Draws recognised boxes over a PreviewView in FIT_CENTER mode. Image and preview share a 16:9
 * stream, so a uniform scale + centring offset maps image pixels to view pixels.
 */
class BoxOverlay @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {
    data class Item(val box: Box, val highlight: Boolean)

    private var items: List<Item> = emptyList()
    private var imgW = 0
    private var imgH = 0
    private val normal = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.argb(160, 250, 249, 244) }
    private val hi = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 7f; color = Color.rgb(116, 229, 189) }

    fun show(imageWidth: Int, imageHeight: Int, boxes: List<Item>) {
        imgW = imageWidth; imgH = imageHeight; items = boxes; invalidate()
    }

    fun clear() { items = emptyList(); invalidate() }

    override fun onDraw(canvas: Canvas) {
        if (imgW == 0 || imgH == 0) return
        val s = minOf(width.toFloat() / imgW, height.toFloat() / imgH)
        val ox = (width - imgW * s) / 2f
        val oy = (height - imgH * s) / 2f
        for (it in items) {
            val b = it.box
            canvas.drawRect(ox + b.left * s, oy + b.top * s, ox + b.right * s, oy + b.bottom * s, if (it.highlight) hi else normal)
        }
    }
}
