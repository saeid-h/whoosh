package com.whoosh.game

import kotlin.math.hypot

/**
 * Stage units: the picture's height is 1, its width [Stage.WIDTH], the origin is top left, and the
 * picture is already mirrored, so a player's left hand is on the left.
 */
object Stage {
    const val WIDTH = 16f / 9f
}

data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(k: Float) = Vec2(x * k, y * k)
    val length: Float get() = hypot(x, y)
}

/** A body point. [seen] is how sure the tracker is that it is visible, 0 to 1. */
data class Point(val at: Vec2, val seen: Float)

/** Indices of the 33 MediaPipe pose points that the games use. */
object Joint {
    const val NOSE = 0
    const val LEFT_EAR = 7
    const val RIGHT_EAR = 8
    const val LEFT_SHOULDER = 11
    const val RIGHT_SHOULDER = 12
    const val LEFT_ELBOW = 13
    const val RIGHT_ELBOW = 14
    const val LEFT_WRIST = 15
    const val RIGHT_WRIST = 16
    const val LEFT_PINKY = 17
    const val RIGHT_PINKY = 18
    const val LEFT_INDEX = 19
    const val RIGHT_INDEX = 20
    const val LEFT_HIP = 23
    const val RIGHT_HIP = 24
    const val LEFT_KNEE = 25
    const val RIGHT_KNEE = 26
    const val LEFT_ANKLE = 27
    const val RIGHT_ANKLE = 28
    const val COUNT = 33
}

class Body(val points: List<Point>) {
    init {
        require(points.size == Joint.COUNT) { "expected ${Joint.COUNT} points, got ${points.size}" }
    }

    operator fun get(joint: Int): Point = points[joint]

    val shoulders: Vec2 = mid(Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER)
    val hips: Vec2 = mid(Joint.LEFT_HIP, Joint.RIGHT_HIP)

    /** Body size as a shoulder width; the torso keeps it stable when a player turns sideways. */
    val scale: Float =
        maxOf(
            (points[Joint.LEFT_SHOULDER].at - points[Joint.RIGHT_SHOULDER].at).length,
            if (minOf(points[Joint.LEFT_HIP].seen, points[Joint.RIGHT_HIP].seen) >= SEEN) {
                (shoulders - hips).length * TORSO_TO_SHOULDERS
            } else {
                0f
            },
        ).coerceAtLeast(0.02f)

    private fun mid(a: Int, b: Int) = (points[a].at + points[b].at) * 0.5f

    companion object {
        const val SEEN = 0.5f
        private const val TORSO_TO_SHOULDERS = 0.65f
    }
}

enum class Side { LEFT, RIGHT }

/** [from] is where the hand was in the previous picture, so hits can be tested along its path. */
data class Hand(val side: Side, val from: Vec2, val at: Vec2, val velocity: Vec2)

/** A locked player. A hand is null when it has been out of sight too long to guess. */
class Player(val slot: Int, val body: Body, val left: Hand?, val right: Hand?) {
    val hands: List<Hand> get() = listOfNotNull(left, right)
}

/** Everyone in one camera picture. [timeNs] is the sensor time of that picture. */
class Tracked(val timeNs: Long, val players: List<Player>)
