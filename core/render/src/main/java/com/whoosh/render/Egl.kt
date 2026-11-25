package com.whoosh.render

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.view.Surface

/** One OpenGL ES 3 context. Every call must come from the thread that owns it. */
class Egl(samples: Int) {
    val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private val config: EGLConfig
    private val context: EGLContext
    private val offscreen: EGLSurface
    private var window: EGLSurface? = null

    init {
        check(EGL14.eglInitialize(display, IntArray(1), 0, IntArray(1), 0)) { "no EGL display" }
        config = choose(samples) ?: choose(0) ?: error("no EGL config")
        val version = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE)
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, version, 0)
        check(context != EGL14.EGL_NO_CONTEXT) { "no OpenGL ES 3 context" }
        val tiny = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        offscreen = EGL14.eglCreatePbufferSurface(display, config, tiny, 0)
        makeCurrent(offscreen)
    }

    private fun choose(samples: Int): EGLConfig? {
        val wish = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16,
            EGL14.EGL_SAMPLES, samples,
            EGL14.EGL_NONE,
        )
        val found = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(display, wish, 0, found, 0, 1, count, 0)
        return found[0].takeIf { count[0] > 0 }
    }

    private fun makeCurrent(surface: EGLSurface) {
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent failed" }
    }

    fun attach(surface: Surface) {
        detach()
        val made =
            EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        check(made != EGL14.EGL_NO_SURFACE) { "no window surface" }
        window = made
        makeCurrent(made)
    }

    fun detach() {
        val old = window ?: return
        window = null
        makeCurrent(offscreen)
        EGL14.eglDestroySurface(display, old)
    }

    /** False when the window is gone; the owner then waits for a new one. */
    fun swap(): Boolean = window?.let { EGL14.eglSwapBuffers(display, it) } ?: false

    fun release() {
        detach()
        EGL14.eglMakeCurrent(
            display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT,
        )
        EGL14.eglDestroySurface(display, offscreen)
        EGL14.eglDestroyContext(display, context)
    }
}
