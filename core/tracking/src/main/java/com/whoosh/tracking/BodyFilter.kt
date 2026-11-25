package com.whoosh.tracking

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Vec2

/** Smooths every point of one player's body. */
class BodyFilter {
    private val xs = List(Joint.COUNT) { OneEuroFilter(MIN_CUTOFF, BETA) }
    private val ys = List(Joint.COUNT) { OneEuroFilter(MIN_CUTOFF, BETA) }

    fun filter(body: Body, dt: Float): Body =
        Body(
            body.points.mapIndexed { i, p ->
                Point(Vec2(xs[i].filter(p.at.x, dt), ys[i].filter(p.at.y, dt)), p.seen)
            }
        )

    private companion object {
        const val MIN_CUTOFF = 1.7f
        const val BETA = 8f
    }
}
