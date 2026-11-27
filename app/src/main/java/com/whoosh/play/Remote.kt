package com.whoosh.play

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.ui.Tokens

/** The choice a touch at [at] means: the nearest, if the touch is near enough to it. */
fun pick(targets: List<Target>, at: Vec2): Target? =
    targets.minByOrNull { (it.at - at).length }?.takeIf { (it.at - at).length <= it.radius * SLACK }

/** A thumb is wide and the circles are small; a touch just beside one still means it. */
private const val SLACK = 1.6f

/** Signs this short go inside the circle, longer names under it. */
private const val SHORT = 3

/**
 * The phone's screen while the TV shows the stage: the TV's choices in the same places, to touch. Only
 * circles and signs, drawn again when the choices change; drawing the stage a second time would heat
 * the phone (ADR 0006).
 */
@Composable
fun Remote(targets: List<Target>, onTap: (Vec2) -> Unit, modifier: Modifier) {
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Tokens.PAPER
    }
    Canvas(
        modifier
            .aspectRatio(Stage.WIDTH, matchHeightConstraintsFirst = true)
            .pointerInput(targets) {
                detectTapGestures { p ->
                    pick(targets, Vec2(p.x / size.height, p.y / size.height))?.let { onTap(it.at) }
                }
            },
    ) {
        val unit = size.height
        drawRect(Color(0xFF101010))
        for (t in targets) {
            val middle = Offset(t.at.x * unit, t.at.y * unit)
            val radius = t.radius * unit
            drawCircle(Color(t.colour), radius, middle)
            drawCircle(Color(Tokens.PAPER), radius, middle, style = Stroke(radius * 0.06f))
            val label = t.label ?: continue
            if (label.length <= SHORT) {
                // Emoji are wider than letters: smaller until the sign fits inside the circle.
                text.textSize = radius * 0.8f
                val wide = text.measureText(label)
                if (wide > radius * 1.4f) text.textSize *= radius * 1.4f / wide
                drawContext.canvas.nativeCanvas.drawText(label, middle.x, middle.y + text.textSize * 0.35f, text)
            } else {
                text.textSize = unit * 0.05f
                drawContext.canvas.nativeCanvas.drawText(label, middle.x, middle.y + radius + text.textSize * 1.2f, text)
            }
        }
    }
}
