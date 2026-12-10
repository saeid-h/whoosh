package com.whoosh.freeze

import com.whoosh.game.Body
import com.whoosh.game.Joint
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Whether a body strikes a pose. Each part of each arm is compared by the way it points, so a child and a
 * parent are judged alike; a part that is not seen is not judged. Forearms are allowed more: wrists are
 * where tracking is least sure.
 */
class Likeness(private val tolerance: Float, private val judgeLean: Boolean) {
    fun matches(body: Body, pose: Pose): Boolean {
        val off = errors(body, pose)
        if (off.size < LEAST_PARTS || off.any { (error, fore) -> error > if (fore) tolerance * FOREARM else tolerance }) {
            return false
        }
        if (!judgeLean || abs(pose.lean) < LEAN_JUDGED) return true
        val lean = (body[Joint.NOSE].at.x - body.shoulders.x) / body.scale
        return lean * pose.lean > 0 && abs(lean) >= abs(pose.lean) / 2
    }

    /** Degrees from the pose for each part that is seen, and whether it is a forearm. */
    fun errors(body: Body, pose: Pose): List<Pair<Float, Boolean>> {
        val out = mutableListOf<Pair<Float, Boolean>>()
        for ((side, arm, joints) in listOf(
            Triple(-1f, pose.left, Triple(Joint.LEFT_SHOULDER, Joint.LEFT_ELBOW, Joint.LEFT_WRIST)),
            Triple(1f, pose.right, Triple(Joint.RIGHT_SHOULDER, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST)),
        )) {
            val (shoulder, elbow, wrist) = joints
            angle(body, shoulder, elbow, side)?.let { out += apart(it, arm.upper) to false }
            angle(body, elbow, wrist, side)?.let { out += apart(it, arm.fore) to true }
        }
        return out
    }

    private companion object {
        /** Three of the four arm parts at least: with less, waving one arm about would do. */
        const val LEAST_PARTS = 3
        const val FOREARM = 1.3f
        const val LEAN_JUDGED = 0.15f

        /** The way from [a] to [b], as an [Arm] angle for the arm on [side]. Null when either is unseen. */
        fun angle(body: Body, a: Int, b: Int, side: Float): Float? {
            if (minOf(body[a].seen, body[b].seen) < Body.SEEN) return null
            val way = body[b].at - body[a].at
            if (way.length < 1e-4f) return null
            return Math.toDegrees(atan2(-way.y.toDouble(), (side * way.x).toDouble())).toFloat()
        }

        fun apart(a: Float, b: Float): Float {
            val d = abs(a - b) % 360f
            return if (d > 180f) 360f - d else d
        }
    }
}
