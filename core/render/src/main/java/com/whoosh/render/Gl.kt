package com.whoosh.render

import android.opengl.GLES30.*
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal fun program(vertex: String, fragment: String): Int {
    val id = glCreateProgram()
    val parts = listOf(compile(GL_VERTEX_SHADER, vertex), compile(GL_FRAGMENT_SHADER, fragment))
    parts.forEach { glAttachShader(id, it) }
    glLinkProgram(id)
    val ok = IntArray(1)
    glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
    check(ok[0] == GL_TRUE) { "link: ${glGetProgramInfoLog(id)}" }
    parts.forEach { glDeleteShader(it) }
    return id
}

private fun compile(type: Int, source: String): Int {
    val id = glCreateShader(type)
    glShaderSource(id, source)
    glCompileShader(id)
    val ok = IntArray(1)
    glGetShaderiv(id, GL_COMPILE_STATUS, ok, 0)
    check(ok[0] == GL_TRUE) { "shader: ${glGetShaderInfoLog(id)}\n$source" }
    return id
}

internal fun direct(bytes: Int): ByteBuffer =
    ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())

/** Covers the target with one triangle; needs no buffers. vUv is 0..1 with y down. */
internal const val FULLSCREEN = """#version 300 es
out vec2 vUv;
void main() {
  vec2 p = vec2(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0);
  vUv = vec2(p.x * 0.5 + 0.5, 0.5 - p.y * 0.5);
  gl_Position = vec4(p, 0.0, 1.0);
}"""
