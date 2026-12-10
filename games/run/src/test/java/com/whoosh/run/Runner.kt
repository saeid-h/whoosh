package com.whoosh.run

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Point
import com.whoosh.game.Vec2

/**
 * A runner standing at [x] with shoulders [size] wide at [y]. [up] lifts the whole body (a jump), [down]
 * lowers it from the hips up (a duck), [knee] raises the left knee if above zero and the right if below,
 * all in shoulder widths.
 */
fun runner(
    x: Float,
    y: Float = 0.4f,
    size: Float = 0.2f,
    up: Float = 0f,
    down: Float = 0f,
    knee: Float = 0f,
): Body {
    val points = MutableList(Joint.COUNT) { Point(Vec2(x, y), 1f) }
    fun put(joint: Int, dx: Float, dy: Float, bend: Float = 1f) {
        points[joint] = Point(Vec2(x + dx * size, y + (dy - up + down * bend) * size), 1f)
    }
    put(Joint.NOSE, 0f, -0.8f)
    put(Joint.LEFT_SHOULDER, -0.5f, 0f); put(Joint.RIGHT_SHOULDER, 0.5f, 0f)
    put(Joint.LEFT_WRIST, -0.6f, 1.4f); put(Joint.RIGHT_WRIST, 0.6f, 1.4f)
    put(Joint.LEFT_HIP, -0.35f, 1.4f, 0.5f); put(Joint.RIGHT_HIP, 0.35f, 1.4f, 0.5f)
    put(Joint.LEFT_KNEE, -0.35f, 2.5f - maxOf(knee, 0f), 0f); put(Joint.RIGHT_KNEE, 0.35f, 2.5f + minOf(knee, 0f), 0f)
    put(Joint.LEFT_ANKLE, -0.35f, 3.5f, 0f); put(Joint.RIGHT_ANKLE, 0.35f, 3.5f, 0f)
    return Body(points)
}

fun player(slot: Int, body: Body) = Player(slot, body, null, null)
