package com.whoosh.render

import android.opengl.GLES30.*
import com.whoosh.game.Stage
import com.whoosh.game.Vec2

/** A mesh laid out for GL. Making one needs no GL, so it can happen on any thread. */
class Packed(mesh: Mesh) {
    internal val count = mesh.vertices.size
    internal val data = direct(count * BYTES)
    internal val middle: Vec3

    init {
        var sum = Vec3(0f, 0f, 0f)
        for (v in mesh.vertices) {
            sum += v.at
            data.putFloat(v.at.x).putFloat(v.at.y).putFloat(v.at.z)
            data.putFloat(v.normal.x).putFloat(v.normal.y).putFloat(v.normal.z)
            data.put((v.colour shr 16).toByte()).put((v.colour shr 8).toByte())
            data.put(v.colour.toByte()).put(-1)
        }
        middle = sum * (1f / count)
        data.flip()
    }

    internal companion object {
        const val BYTES = 28
    }
}

/** A mesh in GL memory. */
class Solid(packed: Packed) {
    internal val array: Int
    private val buffer: Int
    internal val count = packed.count
    internal val middle = packed.middle

    init {
        val ids = IntArray(2)
        glGenVertexArrays(1, ids, 0)
        glGenBuffers(1, ids, 1)
        array = ids[0]
        buffer = ids[1]
        glBindVertexArray(array)
        glBindBuffer(GL_ARRAY_BUFFER, buffer)
        glBufferData(GL_ARRAY_BUFFER, count * Packed.BYTES, packed.data, GL_STATIC_DRAW)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, Packed.BYTES, 0)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, Packed.BYTES, 12)
        glVertexAttribPointer(2, 4, GL_UNSIGNED_BYTE, true, Packed.BYTES, 24)
        for (i in 0..2) glEnableVertexAttribArray(i)
        glBindVertexArray(0)
    }

    fun release() {
        glDeleteVertexArrays(1, intArrayOf(array), 0)
        glDeleteBuffers(1, intArrayOf(buffer), 0)
    }
}

/** Solids in two flat tones with a highlight and an ink outline. */
class ToonPass {
    private val program = program(VERTEX, FRAGMENT)
    private val at = glGetUniformLocation(program, "uAt")
    private val size = glGetUniformLocation(program, "uSize")
    private val turn = glGetUniformLocation(program, "uTurn")
    private val middle = glGetUniformLocation(program, "uMiddle")
    private val line = glGetUniformLocation(program, "uLine")
    private val greyAt = glGetUniformLocation(program, "uGrey")

    /** 1 draws in black and white. */
    var grey = 0f

    fun begin() {
        glEnable(GL_DEPTH_TEST)
        glEnable(GL_CULL_FACE)
        glDisable(GL_BLEND)
        glClear(GL_DEPTH_BUFFER_BIT)
        glUseProgram(program)
    }

    /** [radius] is the size of one mesh unit in stage units; [line] the outline's width. */
    fun draw(solid: Solid, where: Vec2, radius: Float, how: Turn, line: Float = 0.006f) {
        glUniform3f(at, where.x, where.y, 0f)
        glUniform1f(size, radius)
        glUniformMatrix3fv(turn, 1, false, how.columns(), 0)
        glUniform3f(middle, solid.middle.x, solid.middle.y, solid.middle.z)
        glUniform1f(greyAt, grey)
        glBindVertexArray(solid.array)
        // The outline is the solid blown up a little, seen from its inside.
        glCullFace(GL_FRONT)
        glUniform1f(this.line, line)
        glDrawArrays(GL_TRIANGLES, 0, solid.count)
        glCullFace(GL_BACK)
        glUniform1f(this.line, 0f)
        glDrawArrays(GL_TRIANGLES, 0, solid.count)
    }

    fun end() {
        glBindVertexArray(0)
        glDisable(GL_DEPTH_TEST)
        glDisable(GL_CULL_FACE)
    }

    private companion object {
        const val VERTEX = """#version 300 es
layout(location = 0) in vec3 aAt;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec4 aColour;
uniform vec3 uAt;
uniform float uSize;
uniform mat3 uTurn;
uniform vec3 uMiddle;
uniform float uLine;
out vec3 vNormal;
out vec3 vColour;
void main() {
  vec3 p = uTurn * aAt * uSize;
  // Away from the middle, not along the normal: normals split at a cut and would tear the line.
  p += uTurn * normalize(aAt - uMiddle + vec3(1e-4)) * uLine;
  vNormal = uTurn * aNormal;
  vColour = aColour.rgb;
  vec2 stage = vec2(uAt.x + p.x, uAt.y - p.y);
  gl_Position = vec4(stage.x / ${Stage.WIDTH} * 2.0 - 1.0, 1.0 - stage.y * 2.0, -p.z, 1.0);
}"""
        const val FRAGMENT = """#version 300 es
precision mediump float;
uniform highp float uLine;
uniform float uGrey;
in vec3 vNormal;
in vec3 vColour;
out vec4 outColor;
void main() {
  if (uLine > 0.0) { outColor = vec4(0.090, 0.075, 0.122, 1.0); return; }
  vec3 n = normalize(vNormal);
  float light = dot(n, normalize(vec3(-0.45, 0.65, 0.62)));
  vec3 c = vColour * mix(0.66, 1.0, smoothstep(0.08, 0.14, light));
  float shine = dot(n, normalize(vec3(-0.35, 0.50, 0.79)));
  c = mix(c, vec3(1.0), 0.75 * smoothstep(0.955, 0.965, shine));
  c = mix(c, vec3(dot(c, vec3(0.3, 0.6, 0.1))), uGrey);
  outColor = vec4(c, 1.0);
}"""
    }
}
