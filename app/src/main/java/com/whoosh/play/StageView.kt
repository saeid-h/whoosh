package com.whoosh.play

import android.content.Context
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.whoosh.render.GlStage

/** A 16:9 window onto the stage, on the phone or on the TV. */
class StageView(context: Context, private val stage: GlStage) :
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

    override fun surfaceCreated(holder: SurfaceHolder) = Unit

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) =
        stage.attach(this, holder.surface, width, height)

    override fun surfaceDestroyed(holder: SurfaceHolder) = stage.detach(this)

    private companion object {
        const val WIDTH = 1920
        const val HEIGHT = 1080
    }
}
