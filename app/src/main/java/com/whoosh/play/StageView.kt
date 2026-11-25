package com.whoosh.play

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.render.GlStage

/** A 16:9 window onto the stage, on the phone or on the TV. */
class StageView(
    context: Context,
    private val stage: GlStage,
    private val onTap: (Vec2) -> Unit = {},
) :
    SurfaceView(context), SurfaceHolder.Callback {
    init {
        holder.setFixedSize(WIDTH, HEIGHT)
        holder.addCallback(this)
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val h = MeasureSpec.getSize(heightSpec)
        val fit = minOf(w, h * WIDTH / HEIGHT)
        setMeasuredDimension(fit, fit * HEIGHT / WIDTH)
    }

    // Players use their hands; a parent's touch is an extra, so no click for accessibility services.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_DOWN) {
            onTap(Vec2(event.x / width * Stage.WIDTH, event.y / height))
        }
        return true
    }

    override fun surfaceCreated(holder: SurfaceHolder) = Unit

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) =
        stage.attach(this, holder.surface, width, height)

    override fun surfaceDestroyed(holder: SurfaceHolder) = stage.detach(this)

    private companion object {
        const val WIDTH = 1920
        const val HEIGHT = 1080
    }
}
