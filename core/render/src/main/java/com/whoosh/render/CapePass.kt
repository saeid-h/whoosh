package com.whoosh.render

import android.opengl.GLES30.*
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import java.nio.ByteBuffer

/**
 * Where a camera picture shows a person, row by row in four bytes each: the first is 255 for surely and 0
 * for surely not. [from] and [to] are the first and last corner in stage units.
 */
class CutOut(val width: Int, val height: Int, val pixels: ByteBuffer, val from: Vec2, val to: Vec2)

/** Cloth that hangs behind the people in the picture. */
class CapePass {
    private val program = program(VERTEX, FRAGMENT)
    private val cloth = glGetUniformLocation(program, "uCloth")
    private val places = List(MASKS) { glGetUniformLocation(program, "uPlace$it") }
    private val samplers = List(MASKS) { glGetUniformLocation(program, "uMask$it") }
    private val textures = IntArray(MASKS)
    private val sizes = IntArray(MASKS)
    private val ids = IntArray(2)
    private val data = direct(MAX_ROWS * 2 * BYTES).asFloatBuffer()
    private var cutOuts = emptyList<CutOut>()

    init {
        glGenTextures(MASKS, textures, 0)
        glGenBuffers(1, ids, 0)
        glGenVertexArrays(1, ids, 1)
        glBindVertexArray(ids[1])
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        glBufferData(GL_ARRAY_BUFFER, MAX_ROWS * 2 * BYTES, null, GL_STREAM_DRAW)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, BYTES, 0)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, BYTES, 8)
        for (i in 0..1) glEnableVertexAttribArray(i)
        glBindVertexArray(0)
    }

    /** The people who stay in front, for as long as their picture is shown. */
    fun people(found: List<CutOut>) {
        cutOuts = found.take(MASKS)
        cutOuts.forEachIndexed { i, cut ->
            glBindTexture(GL_TEXTURE_2D, textures[i])
            cut.pixels.rewind()
            if (sizes[i] == cut.width * cut.height) {
                glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, cut.width, cut.height, GL_RGBA, GL_UNSIGNED_BYTE, cut.pixels)
            } else {
                sizes[i] = cut.width * cut.height
                glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, cut.width, cut.height, 0, GL_RGBA, GL_UNSIGNED_BYTE, cut.pixels)
                for (p in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, p, GL_LINEAR)
                for (p in listOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T)) glTexParameteri(GL_TEXTURE_2D, p, GL_CLAMP_TO_EDGE)
            }
        }
    }

    /** [left] and [right] are the cloth's edges from top to bottom. */
    fun draw(left: List<Vec2>, right: List<Vec2>, colour: Int) {
        val rows = minOf(left.size, right.size, MAX_ROWS)
        data.clear()
        for (i in 0 until rows) {
            val width = (right[i] - left[i]).length
            val down = i / (rows - 1f)
            data.put(left[i].x).put(left[i].y).put(0f).put(down).put(width)
            data.put(right[i].x).put(right[i].y).put(width).put(down).put(width)
        }
        data.flip()
        glDisable(GL_BLEND)
        glUseProgram(program)
        glUniform3f(cloth, (colour shr 16 and 255) / 255f, (colour shr 8 and 255) / 255f, (colour and 255) / 255f)
        for (i in 0 until MASKS) {
            val cut = cutOuts.getOrNull(i)
            glUniform1i(samplers[i], i)
            // Nobody there: a place outside every picture.
            if (cut == null) glUniform4f(places[i], 9f, 9f, 1f, 1f)
            else glUniform4f(places[i], cut.from.x, cut.from.y, cut.to.x - cut.from.x, cut.to.y - cut.from.y)
            glActiveTexture(GL_TEXTURE0 + i)
            glBindTexture(GL_TEXTURE_2D, textures[i])
        }
        glActiveTexture(GL_TEXTURE0)
        glBindVertexArray(ids[1])
        glBindBuffer(GL_ARRAY_BUFFER, ids[0])
        glBufferData(GL_ARRAY_BUFFER, MAX_ROWS * 2 * BYTES, null, GL_STREAM_DRAW)
        glBufferSubData(GL_ARRAY_BUFFER, 0, rows * 2 * BYTES, data)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, rows * 2)
        glBindVertexArray(0)
    }

    fun release() {
        glDeleteTextures(MASKS, textures, 0)
        glDeleteVertexArrays(1, ids, 1)
        glDeleteBuffers(1, ids, 0)
    }

    private companion object {
        const val MASKS = 2
        const val MAX_ROWS = 16
        const val BYTES = 20
        const val VERTEX = """#version 300 es
layout(location = 0) in vec2 aAt;
// Across times width, down, width: dividing in the fragment keeps folds straight in a cloth that widens.
layout(location = 1) in vec3 aCloth;
out vec2 vAt;
out vec3 vCloth;
void main() {
  vAt = aAt;
  vCloth = aCloth;
  gl_Position = vec4(aAt.x / ${Stage.WIDTH} * 2.0 - 1.0, 1.0 - aAt.y * 2.0, 0.0, 1.0);
}"""
        const val FRAGMENT = """#version 300 es
precision highp float;
uniform vec3 uCloth;
uniform vec4 uPlace0;
uniform vec4 uPlace1;
uniform sampler2D uMask0;
uniform sampler2D uMask1;
in vec2 vAt;
in vec3 vCloth;
out vec4 outColor;
const vec3 INK = vec3(0.090, 0.075, 0.122);
float person(sampler2D mask, vec4 place) {
  vec2 uv = (vAt - place.xy) / place.zw;
  if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) return 0.0;
  return texture(mask, uv).r;
}
void main() {
  float front = max(person(uMask0, uPlace0), person(uMask1, uPlace1));
  if (front > 0.5) discard;
  float across = vCloth.x / vCloth.z;
  float hem = 1.0 - 0.055 * (1.0 - abs(sin(across * 12.566)));
  if (vCloth.y > hem) discard;
  float side = min(vCloth.x, vCloth.z - vCloth.x);
  bool ink = front > 0.25 || side < 0.006 || vCloth.y > hem - 0.016;
  // Folds run from the neck and open towards the hem.
  float fold = sin((across - 0.5) * (30.0 - 8.0 * vCloth.y) + 1.2 * sin(vCloth.y * 5.0));
  vec3 c = uCloth * (fold > 0.35 ? 1.0 : fold > -0.5 ? 0.82 : 0.62);
  outColor = vec4(ink ? INK : c, 1.0);
}"""
    }
}
