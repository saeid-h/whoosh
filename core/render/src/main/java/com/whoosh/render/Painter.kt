package com.whoosh.render

import android.graphics.Bitmap
import android.opengl.GLES30.*
import android.opengl.GLUtils
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Flat shapes, lines and text in stage units. Everything is collected and drawn in few calls.
 * Colours are 0xAARRGGBB.
 */
class Painter {
    private val program = program(VERTEX, FRAGMENT)
    private val buffers = IntArray(2)
    private val data = direct(MAX_VERTICES * BYTES)
    private val white: Int
    private var texture = 0
    private var count = 0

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

    fun triangle(a: Vec2, b: Vec2, c: Vec2, colour: Int) {
        use(white, 3)
        put(a, 0f, 0f, colour)
        put(b, 0f, 0f, colour)
        put(c, 0f, 0f, colour)
    }

    fun rect(left: Float, top: Float, width: Float, height: Float, colour: Int) =
        image(white, left, top, width, height, colour)

    fun image(id: Int, left: Float, top: Float, width: Float, height: Float, colour: Int = -1) {
        use(id, 6)
        val a = Vec2(left, top)
        val b = Vec2(left + width, top)
        val c = Vec2(left + width, top + height)
        val d = Vec2(left, top + height)
        put(a, 0f, 0f, colour); put(b, 1f, 0f, colour); put(c, 1f, 1f, colour)
        put(a, 0f, 0f, colour); put(c, 1f, 1f, colour); put(d, 0f, 1f, colour)
    }

    fun line(a: Vec2, b: Vec2, width: Float, colour: Int, endWidth: Float = width) {
        val way = b - a
        if (way.length < 1e-5f) return
        val side = Vec2(-way.y, way.x) * (0.5f / way.length)
        triangle(a + side * width, b + side * endWidth, b - side * endWidth, colour)
        triangle(a + side * width, b - side * endWidth, a - side * width, colour)
    }

    /** A line with round ends, so that chains of them join cleanly. */
    fun stick(a: Vec2, b: Vec2, width: Float, colour: Int) {
        line(a, b, width, colour)
        disc(a, width / 2, colour)
        disc(b, width / 2, colour)
    }

    fun disc(at: Vec2, radius: Float, colour: Int) = fan(at, colour) { Vec2(cos(it), sin(it)) * radius }

    fun diamond(at: Vec2, radius: Float, colour: Int) {
        val up = Vec2(0f, radius)
        val out = Vec2(radius, 0f)
        triangle(at - up, at + out, at + up, colour)
        triangle(at - up, at + up, at - out, colour)
    }

    /** [part] 0..1 of a ring, clockwise from the top. */
    fun ring(at: Vec2, radius: Float, width: Float, colour: Int, part: Float = 1f) {
        val steps = (SEGMENTS * 2 * part.coerceIn(0f, 1f)).toInt()
        fun edge(i: Int): Vec2 {
            val angle = (i * PI / SEGMENTS - PI / 2).toFloat()
            return at + Vec2(cos(angle), sin(angle)) * radius
        }
        for (i in 0 until steps) line(edge(i), edge(i + 1), width, colour)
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
        data.flip()
        // Orphaning lets the driver keep drawing the previous batch while this one is filled.
        glBufferData(GL_ARRAY_BUFFER, MAX_VERTICES * BYTES, null, GL_STREAM_DRAW)
        glBufferSubData(GL_ARRAY_BUFFER, 0, count * BYTES, data)
        glDrawArrays(GL_TRIANGLES, 0, count)
        glBindVertexArray(0)
        data.clear()
        count = 0
    }

    private inline fun fan(at: Vec2, colour: Int, edge: (Float) -> Vec2) {
        for (i in 0 until SEGMENTS) {
            val a = (i * 2 * PI / SEGMENTS).toFloat()
            val b = ((i + 1) * 2 * PI / SEGMENTS).toFloat()
            triangle(at, at + edge(a), at + edge(b), colour)
        }
    }

    private fun use(id: Int, vertices: Int) {
        if (id != texture || count + vertices > MAX_VERTICES) flush()
        texture = id
    }

    private fun put(at: Vec2, u: Float, v: Float, colour: Int) {
        data.putFloat(at.x).putFloat(at.y).putFloat(u).putFloat(v)
        data.put((colour shr 16).toByte()).put((colour shr 8).toByte())
        data.put(colour.toByte()).put((colour ushr 24).toByte())
        count++
    }

    private companion object {
        const val MAX_VERTICES = 24_000
        const val BYTES = 20
        const val SEGMENTS = 24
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
