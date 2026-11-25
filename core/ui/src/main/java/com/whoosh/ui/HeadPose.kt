package com.whoosh.ui

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Vec2
import kotlin.math.asin
import kotlin.math.atan2

/** Where a head is and which way it faces. Angles in radians; all zero is facing the camera. */
data class HeadPose(val at: Vec2, val radius: Float, val roll: Float, val yaw: Float, val pitch: Float) {
    companion object {
        /** Null when the face is not seen well enough to wear anything. */
        fun of(body: Body): HeadPose? {
            val nose = body[Joint.NOSE]
            val left = body[Joint.LEFT_EAR]
            val right = body[Joint.RIGHT_EAR]
            if (minOf(nose.seen, left.seen, right.seen) < Body.SEEN) return null
            val across = right.at - left.at
            val roll = atan2(across.y, across.x)
            // Turning the head brings the ears together, so a share of the shoulders is the floor.
            val radius = maxOf(across.length * EARS, body.scale * SHOULDERS)
            val middle = (left.at + right.at) * 0.5f
            val off = nose.at - middle
            // Along the ears' line is turning, across it is nodding.
            val along = (off.x * across.x + off.y * across.y) / across.length.coerceAtLeast(1e-4f)
            val down = (off.y * across.x - off.x * across.y) / across.length.coerceAtLeast(1e-4f)
            return HeadPose(
                middle,
                radius,
                roll,
                asin((along / radius).coerceIn(-0.9f, 0.9f)),
                asin((down / radius - LEVEL).coerceIn(-0.7f, 0.7f)),
            )
        }

        private const val EARS = 0.62f
        private const val SHOULDERS = 0.28f

        /** A level head shows the nose this far below the ears. */
        private const val LEVEL = 0.18f
    }
}
