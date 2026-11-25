package com.whoosh.play

import android.app.Activity
import android.app.Presentation
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.widget.FrameLayout
import com.whoosh.render.GlStage

/**
 * Moves the stage to a TV while one is connected, over HDMI or Smart View. If the system refuses, the
 * phone keeps the stage and its mirrored screen is what the TV shows.
 */
class TvOutput(
    private val activity: Activity,
    private val stage: GlStage,
    private val onChange: (String?) -> Unit,
) : DisplayManager.DisplayListener {
    private val manager = activity.getSystemService(DisplayManager::class.java)
    private var shown: TvScreen? = null

    fun start() {
        manager.registerDisplayListener(this, null)
        update()
    }

    fun stop() {
        manager.unregisterDisplayListener(this)
        close()
    }

    override fun onDisplayAdded(id: Int) = update()

    override fun onDisplayRemoved(id: Int) = update()

    override fun onDisplayChanged(id: Int) = Unit

    private fun update() {
        val tv = manager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).firstOrNull()
        if (tv?.displayId == shown?.display?.displayId) return
        close()
        if (tv == null) return onChange(null)
        Log.i(TAG, "tv ${tv.name} ${tv.mode.physicalWidth}x${tv.mode.physicalHeight}@${tv.refreshRate}")
        val screen = TvScreen(activity, tv, stage)
        try {
            screen.show()
            shown = screen
            onChange(tv.name)
        } catch (e: WindowManager.InvalidDisplayException) {
            Log.w(TAG, "tv refused, mirroring instead", e)
            onChange(null)
        }
    }

    private fun close() {
        shown?.dismiss()
        shown = null
    }

    private class TvScreen(activity: Activity, display: Display, private val stage: GlStage) :
        Presentation(activity, display) {
        override fun onCreate(saved: Bundle?) {
            super.onCreate(saved)
            val frame = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
            val full = FrameLayout.LayoutParams.MATCH_PARENT
            frame.addView(StageView(context, stage), FrameLayout.LayoutParams(full, full, Gravity.CENTER))
            setContentView(frame)
        }
    }

    private companion object {
        const val TAG = "Whoosh.Tv"
    }
}
