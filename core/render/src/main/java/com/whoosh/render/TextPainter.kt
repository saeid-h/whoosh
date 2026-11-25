package com.whoosh.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES30.glDeleteTextures
import com.whoosh.game.Vec2
import kotlin.math.ceil

/**
 * Comic lettering. Android's own text engine shapes it, so Persian joins and runs correctly. Each
 * text is drawn once and kept; changing numbers push out the oldest.
 */
class TextPainter(private val painter: Painter, private val face: Typeface) {
    private class Entry(val texture: Int, val aspect: Float)

    private val known = LinkedHashMap<String, Entry>(32, 0.75f, true)

    /** [height] is the height of the letters' box; [align] 0 is left, 0.5 centre, 1 right. */
    fun draw(
        text: String,
        at: Vec2,
        height: Float,
        fill: Int,
        outline: Int,
        align: Float = 0.5f,
    ) {
        if (text.isEmpty()) return
        val entry = known.getOrPut("$fill/$outline/$text") { render(text, fill, outline) }
        val width = height * entry.aspect
        painter.image(entry.texture, at.x - width * align, at.y - height / 2, width, height)
        if (known.size > MAX) {
            painter.flush()
            known.remove(known.keys.first())?.let { glDeleteTextures(1, intArrayOf(it.texture), 0) }
        }
    }

    private fun render(text: String, fill: Int, outline: Int): Entry {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = face
            textSize = SIZE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = SIZE * 0.14f
        }
        val metrics = paint.fontMetrics
        val pad = paint.strokeWidth
        val w = ceil(paint.measureText(text) + pad * 2).toInt().coerceAtLeast(1)
        val h = ceil(metrics.descent - metrics.ascent + pad * 2).toInt()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val y = pad - metrics.ascent
        paint.style = Paint.Style.STROKE
        paint.color = outline
        canvas.drawText(text, pad, y, paint)
        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawText(text, pad, y, paint)
        val texture = painter.upload(bitmap)
        bitmap.recycle()
        return Entry(texture, w.toFloat() / h)
    }

    private companion object {
        const val MAX = 96
        const val SIZE = 120f
    }
}
