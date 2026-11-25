package com.whoosh.tracking

import com.whoosh.game.Body
import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.Side
import com.whoosh.game.Vec2

/**
 * Follows one hand. The pose model often loses a wrist for a few pictures during a fast swing, so a
 * lost hand keeps going for [PREDICT_S] before it counts as gone.
 */
class HandTracker(private val side: Side) {
    private var last: Vec2? = null
    private var velocity = Vec2(0f, 0f)
    private var lostFor = 0f

    fun update(body: Body, dt: Float): Hand? {
        val seen = locate(body)
        val before = last
        val now =
            when {
                seen != null -> {
                    lostFor = 0f
                    seen
                }
                before != null && lostFor + dt <= PREDICT_S -> {
                    lostFor += dt
                    before + velocity * dt
                }
                else -> {
                    last = null
                    velocity = Vec2(0f, 0f)
                    return null
                }
            }
        if (seen != null && before != null && dt > 0f) {
            val measured = (now - before) * (1f / dt)
            velocity = velocity + (measured - velocity) * VELOCITY_BLEND
        }
        last = now
        return Hand(side, before ?: now, now, velocity)
    }

    /** The palm, which lies beyond the wrist the model reports. */
    private fun locate(body: Body): Vec2? {
        val left = side == Side.LEFT
        val wrist = body[if (left) Joint.LEFT_WRIST else Joint.RIGHT_WRIST]
        if (wrist.seen < MIN_SEEN) return null
        val index = body[if (left) Joint.LEFT_INDEX else Joint.RIGHT_INDEX]
        val pinky = body[if (left) Joint.LEFT_PINKY else Joint.RIGHT_PINKY]
        if (minOf(index.seen, pinky.seen) >= MIN_SEEN) return (index.at + pinky.at) * 0.5f
        val elbow = body[if (left) Joint.LEFT_ELBOW else Joint.RIGHT_ELBOW]
        return if (elbow.seen >= MIN_SEEN) wrist.at + (wrist.at - elbow.at) * PALM else wrist.at
    }

    private companion object {
        const val MIN_SEEN = 0.4f
        const val PREDICT_S = 0.12f
        const val VELOCITY_BLEND = 0.7f
        const val PALM = 0.3f
    }
}
