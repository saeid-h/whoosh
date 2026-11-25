package com.whoosh.render

import android.hardware.HardwareBuffer
import android.opengl.EGLDisplay
import android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES
import android.opengl.GLES30.*
import androidx.opengl.EGLExt
import androidx.opengl.EGLImageKHR

/** One camera picture. [close] gives its memory back to the camera, so nothing may use it after. */
class Picture(
    val timeNs: Long,
    val buffer: HardwareBuffer,
    val rotation: Int,
    private val onClose: () -> Unit,
) : AutoCloseable {
    override fun close() {
        buffer.close()
        onClose()
    }
}

/**
 * Makes camera pictures readable by GL without copying. The camera reuses a handful of buffers, so
 * each is imported once and found again by its id.
 */
class PictureTextures(private val display: EGLDisplay) {
    private class Entry(val texture: Int, val image: EGLImageKHR)

    private val known = LinkedHashMap<Long, Entry>(16, 0.75f, true)

    fun bind(picture: Picture) {
        val entry = known.getOrPut(picture.buffer.id) { import(picture.buffer) }
        glBindTexture(GL_TEXTURE_EXTERNAL_OES, entry.texture)
        if (known.size > MAX) known.remove(known.keys.first())?.let(::drop)
    }

    fun release() {
        known.values.forEach(::drop)
        known.clear()
    }

    private fun import(buffer: HardwareBuffer): Entry {
        val image = EGLExt.eglCreateImageFromHardwareBuffer(display, buffer)
            ?: error("camera buffer cannot be used as a texture")
        val id = IntArray(1)
        glGenTextures(1, id, 0)
        glBindTexture(GL_TEXTURE_EXTERNAL_OES, id[0])
        for (p in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) {
            glTexParameteri(GL_TEXTURE_EXTERNAL_OES, p, GL_LINEAR)
        }
        for (p in listOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T)) {
            glTexParameteri(GL_TEXTURE_EXTERNAL_OES, p, GL_CLAMP_TO_EDGE)
        }
        EGLExt.glEGLImageTargetTexture2DOES(GL_TEXTURE_EXTERNAL_OES, image)
        return Entry(id[0], image)
    }

    private fun drop(entry: Entry) {
        glDeleteTextures(1, intArrayOf(entry.texture), 0)
        EGLExt.eglDestroyImageKHR(display, entry.image)
    }

    private companion object {
        const val MAX = 16
    }
}
