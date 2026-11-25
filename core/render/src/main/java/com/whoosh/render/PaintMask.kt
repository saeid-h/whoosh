package com.whoosh.render

import android.opengl.GLES30.*
import com.whoosh.game.Stage
import com.whoosh.game.Vec2

/** Remembers where paint landed, so that colour stays there for the rest of the round. */
class PaintMask {
    private val program = program(VERTEX, FRAGMENT)
    private val at = glGetUniformLocation(program, "uAt")
    private val radius = glGetUniformLocation(program, "uRadius")
    private val seed = glGetUniformLocation(program, "uSeed")
    private val ids = IntArray(2)
    private val viewport = IntArray(4)
    val texture: Int get() = ids[0]

    init {
        glGenTextures(1, ids, 0)
        glBindTexture(GL_TEXTURE_2D, ids[0])
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_R8, WIDTH, HEIGHT)
        for (p in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) {
            glTexParameteri(GL_TEXTURE_2D, p, GL_LINEAR)
        }
        for (p in listOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T)) {
            glTexParameteri(GL_TEXTURE_2D, p, GL_CLAMP_TO_EDGE)
        }
        glGenFramebuffers(1, ids, 1)
        within {
            glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, ids[0], 0)
            check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE)
        }
        clear()
    }

    fun clear() = within {
        glClearColor(0f, 0f, 0f, 0f)
        glClear(GL_COLOR_BUFFER_BIT)
    }

    fun splat(where: Vec2, size: Float, shape: Float) = within {
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_COLOR)
        glUseProgram(program)
        glUniform2f(at, where.x, where.y)
        glUniform1f(radius, size)
        glUniform1f(seed, shape)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)
        glDisable(GL_BLEND)
    }

    private inline fun within(draw: () -> Unit) {
        glGetIntegerv(GL_VIEWPORT, viewport, 0)
        glBindFramebuffer(GL_FRAMEBUFFER, ids[1])
        glViewport(0, 0, WIDTH, HEIGHT)
        draw()
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glViewport(viewport[0], viewport[1], viewport[2], viewport[3])
    }

    private companion object {
        const val WIDTH = 640
        const val HEIGHT = 360
        const val VERTEX = """#version 300 es
uniform vec2 uAt;
uniform float uRadius;
out vec2 vAt;
void main() {
  vAt = vec2(gl_VertexID % 2, gl_VertexID / 2) * 2.0 - 1.0;
  vec2 p = uAt + vAt * uRadius;
  gl_Position = vec4(p.x / ${Stage.WIDTH} * 2.0 - 1.0, 1.0 - p.y * 2.0, 0.0, 1.0);
}"""
        const val FRAGMENT = """#version 300 es
precision highp float;
uniform float uSeed;
in vec2 vAt;
out vec4 outColor;
void main() {
  float a = atan(vAt.y, vAt.x);
  float edge = 0.66 + 0.10 * sin(a * 5.0 + uSeed) + 0.08 * sin(a * 9.0 - uSeed * 2.3)
    + 0.06 * sin(a * 14.0 + uSeed * 4.1);
  outColor = vec4(1.0 - smoothstep(edge - 0.05, edge, length(vAt)));
}"""
    }
}
