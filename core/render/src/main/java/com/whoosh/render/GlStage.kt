package com.whoosh.render

import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.util.Log
import android.view.Choreographer
import android.view.Surface
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** What is drawn on the stage. Called on the drawing thread only. */
interface GlScene {
    fun create(egl: Egl)

    fun draw(width: Int, height: Int, frameTimeNs: Long)

    fun release()
}

/**
 * Draws a scene once per display refresh onto whichever surface is attached: the phone's or the TV's.
 * The scene and its textures survive moving from one to the other.
 */
class GlStage(private val scene: GlScene) {
    private val thread = HandlerThread("whoosh-gl", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val handler = Handler(thread.looper)
    private var egl: Egl? = null
    private var size: Pair<Int, Int>? = null
    private var owner: Any? = null
    private var lastNs = 0L
    private val tick = Choreographer.FrameCallback(::frame)

    /** [by] identifies the caller so that a late [detach] cannot take away someone else's surface. */
    fun attach(by: Any, surface: Surface, width: Int, height: Int) {
        handler.post {
            val gl = egl ?: Egl(SAMPLES).also { egl = it; scene.create(it) }
            gl.attach(surface)
            surface.setFrameRate(FPS, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE)
            owner = by
            if (size == null) Choreographer.getInstance().postFrameCallback(tick)
            size = width to height
        }
    }

    /** Returns once the surface is no longer in use; Android destroys it right after. */
    fun detach(by: Any) = onThread {
        if (owner === by) {
            owner = null
            size = null
            Choreographer.getInstance().removeFrameCallback(tick)
            egl?.detach()
        }
    }

    fun release() {
        onThread {
            Choreographer.getInstance().removeFrameCallback(tick)
            if (egl != null) scene.release()
            egl?.release()
            egl = null
        }
        thread.quitSafely()
    }

    private fun frame(timeNs: Long) {
        val (width, height) = size ?: return
        Choreographer.getInstance().postFrameCallback(tick)
        // The phone's own screen may refresh at 120 Hz; drawing that often only makes heat.
        if (timeNs - lastNs < MIN_GAP_NS) return
        lastNs = timeNs
        scene.draw(width, height, timeNs)
        if (egl?.swap() != true) Log.w(TAG, "surface lost")
    }

    private fun onThread(block: () -> Unit) {
        val done = CountDownLatch(1)
        handler.post { block(); done.countDown() }
        done.await(1, TimeUnit.SECONDS)
    }

    private companion object {
        const val TAG = "Whoosh.Stage"
        const val SAMPLES = 4
        const val FPS = 60f
        const val MIN_GAP_NS = 12_000_000L
    }
}
