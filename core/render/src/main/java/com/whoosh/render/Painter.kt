package com.whoosh.render

import android.graphics.Bitmap
import android.opengl.GLES30.*
import android.opengl.GLUtils
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Flat shapes, lines and text in stage units. Everything is collected and drawn in few calls.
 * Colours are 0xAARRGGBB.
 */
class Painter {
    private val program = program(VERTEX, FRAGMENT)
    private val buffers = IntArray(2)
    private val floats = FloatArray(MAX_VERTICES * FLOATS)
    private val data = direct(MAX_VERTICES * BYTES).asFloatBuffer()
    private val white: Int
    private var texture = 0
    private var count = 0

    /** 1 draws in black and white, for pictures that are not coloured in yet. */
    var grey = 0f

    init {
        glGenBuffers(1, buffers, 0)
        glGenVertexArrays(1, buffers, 1)
        glBindVertexArray(buffers[1])
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0])
        glBufferData(GL_ARRAY_BUFFER, MAX_VERTICES * BYTES, null, GL_STREAM_DRAW)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, BYTES, 0)
        glVertexAttribPointer(1, 2, GL_FLOAT, false, BYTES, 8)
        glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, BYTES, 16)
        for (i in 0..2) glEnableVertexAttribArray(i)
        glBindVertexArray(0)
        val dot = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply { eraseColor(-1) }
        white = upload(dot)
        dot.recycle()
    }

    fun upload(bitmap: Bitmap): Int {
        val id = IntArray(1)
        glGenTextures(1, id, 0)
        glBindTexture(GL_TEXTURE_2D, id[0])
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bitmap, 0)
        glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        return id[0]
    }

    fun triangle(a: Vec2, b: Vec2, c: Vec2, colour: Int) =
        triangle(a.x, a.y, b.x, b.y, c.x, c.y, colour)

    // Thousands of these are drawn per frame, so they take numbers: objects would keep the garbage
    // collector busy in the middle of a swing.
    private fun triangle(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, colour: Int) {
        use(white, 3)
        put(ax, ay, 0f, 0f, colour)
        put(bx, by, 0f, 0f, colour)
        put(cx, cy, 0f, 0f, colour)
    }

    fun rect(left: Float, top: Float, width: Float, height: Float, colour: Int) =
        image(white, left, top, width, height, colour)

    fun image(id: Int, left: Float, top: Float, width: Float, height: Float, colour: Int = -1) {
        use(id, 6)
        val right = left + width
        val bottom = top + height
        put(left, top, 0f, 0f, colour)
        put(right, top, 1f, 0f, colour)
        put(right, bottom, 1f, 1f, colour)
        put(left, top, 0f, 0f, colour)
        put(right, bottom, 1f, 1f, colour)
        put(left, bottom, 0f, 1f, colour)
    }

    fun line(a: Vec2, b: Vec2, width: Float, colour: Int, endWidth: Float = width) {
        val wx = b.x - a.x
        val wy = b.y - a.y
        val long = hypot(wx, wy)
        if (long < 1e-5f) return
        val nx = -wy / long * 0.5f
        val ny = wx / long * 0.5f
        val ax = nx * width
        val ay = ny * width
        val bx = nx * endWidth
        val by = ny * endWidth
        triangle(a.x + ax, a.y + ay, b.x + bx, b.y + by, b.x - bx, b.y - by, colour)
        triangle(a.x + ax, a.y + ay, b.x - bx, b.y - by, a.x - ax, a.y - ay, colour)
    }

    /** A line with round ends, so that chains of them join cleanly. */
    fun stick(a: Vec2, b: Vec2, width: Float, colour: Int) {
        line(a, b, width, colour)
        disc(a, width / 2, colour)
        disc(b, width / 2, colour)
    }

    fun disc(at: Vec2, radius: Float, colour: Int) {
        // Large circles need more corners to look round; small ones are many and need few.
        val step = if (radius > 0.06f) 1 else if (radius > 0.02f) 2 else 4
        var i = 0
        while (i < SEGMENTS) {
            val j = i + step
            triangle(
                at.x, at.y, at.x + COS[i] * radius, at.y + SIN[i] * radius,
                at.x + COS[j] * radius, at.y + SIN[j] * radius, colour,
            )
            i = j
        }
    }

    fun diamond(at: Vec2, radius: Float, colour: Int) {
        triangle(at.x, at.y - radius, at.x + radius, at.y, at.x, at.y + radius, colour)
        triangle(at.x, at.y - radius, at.x, at.y + radius, at.x - radius, at.y, colour)
    }

    /** [part] 0..1 of a ring, clockwise from the top. */
    fun ring(at: Vec2, radius: Float, width: Float, colour: Int, part: Float = 1f) {
        val inner = radius - width / 2
        val outer = radius + width / 2
        val steps = (SEGMENTS * part.coerceIn(0f, 1f)).toInt()
        for (i in 0 until steps) {
            val s0 = SIN[i]
            val c0 = -COS[i]
            val s1 = SIN[i + 1]
            val c1 = -COS[i + 1]
            triangle(
                at.x + s0 * inner, at.y + c0 * inner, at.x + s0 * outer, at.y + c0 * outer,
                at.x + s1 * outer, at.y + c1 * outer, colour,
            )
            triangle(
                at.x + s0 * inner, at.y + c0 * inner, at.x + s1 * outer, at.y + c1 * outer,
                at.x + s1 * inner, at.y + c1 * inner, colour,
            )
        }
    }

    fun flush() {
        if (count == 0) return
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        glUseProgram(program)
        glActiveTexture(GL_TEXTURE0)
        glBindTexture(GL_TEXTURE_2D, texture)
        glBindVertexArray(buffers[1])
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0])
        data.clear()
        data.put(floats, 0, count * FLOATS).flip()
        // Orphaning lets the driver keep drawing the previous batch while this one is filled.
        glBufferData(GL_ARRAY_BUFFER, MAX_VERTICES * BYTES, null, GL_STREAM_DRAW)
        glBufferSubData(GL_ARRAY_BUFFER, 0, count * BYTES, data)
        glDrawArrays(GL_TRIANGLES, 0, count)
        glBindVertexArray(0)
        count = 0
    }

    private fun use(id: Int, vertices: Int) {
        if (id != texture || count + vertices > MAX_VERTICES) flush()
        texture = id
    }

    private fun put(x: Float, y: Float, u: Float, v: Float, colour: Int) {
        val at = count * FLOATS
        floats[at] = x
        floats[at + 1] = y
        floats[at + 2] = u
        floats[at + 3] = v
        val shown = if (grey > 0f) greyed(colour) else colour
        // The colour's four bytes travel as one float: red first in memory, as GL reads them.
        floats[at + 4] = Float.fromBits(
            (shown and 0xFF00FF00.toInt()) or ((shown and 0xFF) shl 16) or ((shown shr 16) and 0xFF)
        )
        count++
    }

    private fun greyed(colour: Int): Int {
        val r = (colour shr 16) and 0xFF
        val g = (colour shr 8) and 0xFF
        val b = colour and 0xFF
        val y = (r * 3 + g * 6 + b) / 10
        fun to(v: Int) = (v + (y - v) * grey).toInt()
        return (colour and 0xFF000000.toInt()) or (to(r) shl 16) or (to(g) shl 8) or to(b)
    }

    private companion object {
        const val MAX_VERTICES = 24_000
        const val BYTES = 20
        const val FLOATS = 5
        const val SEGMENTS = 64
        val COS = FloatArray(SEGMENTS + 1) { cos(it * 2 * PI / SEGMENTS).toFloat() }
        val SIN = FloatArray(SEGMENTS + 1) { sin(it * 2 * PI / SEGMENTS).toFloat() }
        const val VERTEX = """#version 300 es
layout(location = 0) in vec2 aAt;
layout(location = 1) in vec2 aUv;
layout(location = 2) in vec4 aColour;
out vec2 vUv;
out vec4 vColour;
void main() {
  vUv = aUv;
  vColour = vec4(aColour.rgb * aColour.a, aColour.a);
  gl_Position = vec4(aAt.x / ${Stage.WIDTH} * 2.0 - 1.0, 1.0 - aAt.y * 2.0, 0.0, 1.0);
}"""
        // Bitmaps arrive premultiplied, so vertex colours are premultiplied to match.
        const val FRAGMENT = """#version 300 es
precision mediump float;
uniform sampler2D uTexture;
in vec2 vUv;
in vec4 vColour;
out vec4 outColor;
void main() { outColor = texture(uTexture, vUv) * vColour; }"""
    }
}
