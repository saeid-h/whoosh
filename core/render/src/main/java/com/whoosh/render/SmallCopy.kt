package com.whoosh.render

import android.opengl.GLES30.*
import java.nio.ByteBuffer

/** Shrinks a camera picture into memory for the pose model: upright, unmirrored, top row first. */
class SmallCopy(val width: Int, val height: Int, private val textures: PictureTextures) {
    private val program = program(FLIPPED, COPY)
    private val map = glGetUniformLocation(program, "uMap")
    private val ids = IntArray(2)
    val pixels: ByteBuffer = direct(width * height * 4)

    init {
        glGenTextures(1, ids, 0)
        glBindTexture(GL_TEXTURE_2D, ids[0])
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_RGBA8, width, height)
        glGenFramebuffers(1, ids, 1)
        glBindFramebuffer(GL_FRAMEBUFFER, ids[1])
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, ids[0], 0)
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE)
    }

    fun take(picture: Picture, from: PictureMap) {
        glBindFramebuffer(GL_FRAMEBUFFER, ids[1])
        glViewport(0, 0, width, height)
        glUseProgram(program)
        glUniformMatrix3fv(map, 1, false, from.columns(), 0)
        glActiveTexture(GL_TEXTURE0)
        textures.bind(picture)
        glDrawArrays(GL_TRIANGLES, 0, 3)
        pixels.rewind()
        glReadPixels(0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, pixels)
    }

    private companion object {
        // GL reads bottom row first, so drawing upside down puts the top row first in memory.
        val FLIPPED = FULLSCREEN.replace("0.5 - p.y", "0.5 + p.y")
        const val COPY = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;
uniform samplerExternalOES uCam;
uniform highp mat3 uMap;
in highp vec2 vUv;
out vec4 outColor;
void main() { outColor = texture(uCam, (uMap * vec3(vUv, 1.0)).xy); }"""
    }
}
