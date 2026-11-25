package com.whoosh.ui

import com.whoosh.game.Vec2
import com.whoosh.render.Painter
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** A star-shaped comic burst with an ink edge. */
fun Painter.burst(at: Vec2, radius: Float, fill: Int, points: Int = 12, turn: Float = 0f) {
    for ((grow, colour) in listOf(1.10f to Tokens.INK, 1f to fill)) {
        val edge = List(points * 2) { i ->
            val angle = (i * PI / points).toFloat() + turn
            val r = radius * (if (i % 2 == 0) 1f else 0.70f) * grow
            at + Vec2(cos(angle), sin(angle) * 0.82f) * r
        }
        for (i in edge.indices) triangle(at, edge[i], edge[(i + 1) % edge.size], colour)
    }
}

/** Five-pointed star for scores and results. */
fun Painter.star(at: Vec2, radius: Float, fill: Int) {
    for ((grow, colour) in listOf(1.22f to Tokens.INK, 1f to fill)) {
        val edge = List(10) { i ->
            val angle = (i * PI / 5 - PI / 2).toFloat()
            at + Vec2(cos(angle), sin(angle)) * (radius * grow * if (i % 2 == 0) 1f else 0.5f)
        }
        for (i in edge.indices) triangle(at, edge[i], edge[(i + 1) % edge.size], colour)
    }
}

fun Painter.heart(at: Vec2, size: Float, fill: Int) {
    for ((grow, colour) in listOf(1.3f to Tokens.INK, 1f to fill)) {
        val s = size * grow
        disc(at + Vec2(-s * 0.45f, -s * 0.2f), s * 0.52f, colour)
        disc(at + Vec2(s * 0.45f, -s * 0.2f), s * 0.52f, colour)
        triangle(at + Vec2(-s * 0.93f, 0f), at + Vec2(s * 0.93f, 0f), at + Vec2(0f, s * 1.05f), colour)
    }
}

/** Grows past its size and settles, for things that pop up. */
fun pop(age: Float, time: Float = 0.25f): Float {
    val t = min(age / time, 1f)
    return 1f + 2.7f * (t - 1) * (t - 1) * (t - 1) + 1.7f * (t - 1) * (t - 1)
}
