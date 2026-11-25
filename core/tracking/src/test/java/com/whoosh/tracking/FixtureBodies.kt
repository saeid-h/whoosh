package com.whoosh.tracking

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Vec2

/** A person standing at [x] whose shoulders are [size] wide. */
fun person(
    x: Float,
    y: Float = 0.45f,
    size: Float = 0.2f,
    leftWrist: Vec2 = Vec2(x - size, y + size),
    wristSeen: Float = 1f,
): Body {
    val points = MutableList(Joint.COUNT) { Point(Vec2(x, y), 1f) }
    fun put(joint: Int, at: Vec2, seen: Float = 1f) { points[joint] = Point(at, seen) }
    put(Joint.LEFT_SHOULDER, Vec2(x - size / 2, y))
    put(Joint.RIGHT_SHOULDER, Vec2(x + size / 2, y))
    put(Joint.LEFT_HIP, Vec2(x - size / 3, y + size * 1.4f))
    put(Joint.RIGHT_HIP, Vec2(x + size / 3, y + size * 1.4f))
    for (j in listOf(Joint.LEFT_WRIST, Joint.LEFT_INDEX, Joint.LEFT_PINKY)) put(j, leftWrist, wristSeen)
    return Body(points)
}
