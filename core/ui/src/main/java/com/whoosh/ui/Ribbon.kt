package com.whoosh.ui

import com.whoosh.game.Vec2
import com.whoosh.render.Painter

/** The trail behind a hand, with an ink edge. */
class Ribbon(private val seconds: Float = 0.22f) {
    private val trail = ArrayDeque<Pair<Float, Vec2>>()

    /** [at] is null while the hand is out of sight. */
    fun follow(at: Vec2?, now: Float) {
        if (at != null) trail.addLast(now to at)
        while (trail.isNotEmpty() && now - trail.first().first > seconds) trail.removeFirst()
    }

    fun draw(painter: Painter, width: Float, colour: Int) {
        for ((wide, tint) in listOf(1.4f to Tokens.INK, 1f to colour)) {
            for (i in 0 until trail.size - 1) {
                val grow = width * wide / trail.size
                painter.line(trail[i].second, trail[i + 1].second, grow * i, tint, grow * (i + 1))
            }
        }
    }
}
