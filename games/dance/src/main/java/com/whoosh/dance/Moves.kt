package com.whoosh.dance

import com.whoosh.game.Level
import com.whoosh.game.Vec2
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A way to stand, in shoulder widths from between the shoulders, as seen on the stage: the left hand is on
 * the left. [lean] goes sideways, [bob] down; they are for show, only hands are judged.
 */
data class Pose(val left: Vec2, val right: Vec2, val lean: Float = 0f, val bob: Float = 0f)

/** Our own moves, upper body only: at 1.5 m the feet are often out of the picture. One cycle is two beats. */
enum class Move(val hard: Boolean = false) {
    /** Both hands high, from side to side. */
    WAVE,

    /** One hand up while the other is down. */
    PUMP,

    /** Both hands low, from side to side. */
    SWING,

    /** Hands wide apart, then together. */
    CLAP,

    /** Arms out like wings that tip from side to side. */
    PLANE,

    /** Arms out, both up, both down. */
    FLAP,

    /** Arms cross in front and open high. */
    CROSS(hard = true),

    /** Both hands from low on one side to high on the other. */
    SCOOP(hard = true);

    /** [beat] is in beats since the move began. Whole beats are the ends of the movement. */
    fun at(beat: Float): Pose {
        val s = cos(beat * PI.toFloat())
        val bob = 0.10f * abs(sin(beat * PI.toFloat()))
        return when (this) {
            WAVE -> Pose(Vec2(-0.8f + 0.47f * s, -1.15f), Vec2(0.8f + 0.47f * s, -1.15f), 0.18f * s, bob)
            PUMP -> Pose(Vec2(-0.8f, -0.25f - 0.75f * s), Vec2(0.8f, -0.25f + 0.75f * s), 0.06f * s, bob)
            SWING -> Pose(Vec2(-0.3f + 0.7f * s, 0.7f), Vec2(0.3f + 0.7f * s, 0.7f), 0.18f * s, bob)
            CLAP -> Pose(Vec2(-0.65f - 0.5f * s, 0.15f), Vec2(0.65f + 0.5f * s, 0.15f), 0f, bob)
            PLANE -> Pose(Vec2(-1.2f, 0.05f + 0.6f * s), Vec2(1.2f, 0.05f - 0.6f * s), -0.16f * s, bob)
            FLAP -> Pose(Vec2(-1.1f, -0.1f - 0.65f * s), Vec2(1.1f, -0.1f - 0.65f * s), 0f, 0.06f - 0.06f * s)
            CROSS -> Pose(Vec2(-0.35f - 0.75f * s, 0.05f - 0.6f * s), Vec2(0.35f + 0.75f * s, 0.05f - 0.6f * s), 0f, bob)
            SCOOP -> Pose(Vec2(-0.35f + 0.6f * s, 0.1f - 0.5f * s), Vec2(0.35f + 0.6f * s, 0.1f - 0.5f * s), 0.16f * s, bob)
        }
    }

    companion object {
        fun of(level: Level) = entries.filter { level == Level.HERO || !it.hard }
    }
}

/**
 * How the hands got from one end of a movement to the other, and how high they were: what is compared.
 * Null when not seen.
 */
class Step(val left: Vec2?, val right: Vec2?, private val leftHeight: Float, private val rightHeight: Float) {
    /** Over the hands that both have. Null when there is nothing to compare. */
    fun against(wanted: Step, least: Float): Match? {
        var dot = 0f
        var mine = 0f
        var theirs = 0f
        var off = 0f
        var hands = 0
        for ((a, b) in listOf(left to wanted.left, right to wanted.right)) {
            if (a == null || b == null) continue
            dot += a.x * b.x + a.y * b.y
            mine += a.x * a.x + a.y * a.y
            theirs += b.x * b.x + b.y * b.y
            hands++
        }
        if (left != null && wanted.left != null) off += leftHeight - wanted.leftHeight
        if (right != null && wanted.right != null) off += rightHeight - wanted.rightHeight
        if (theirs < least * least) return null
        return Match(dot / theirs, if (mine < 1e-6f) 0f else dot / sqrt(mine * theirs), abs(off) / hands)
    }

    companion object {
        fun between(fromLeft: Vec2?, fromRight: Vec2?, toLeft: Vec2?, toRight: Vec2?): Step {
            fun way(a: Vec2?, b: Vec2?) = if (a == null || b == null) null else b - a
            fun height(a: Vec2?, b: Vec2?) = if (a == null || b == null) 0f else (a.y + b.y) / 2
            return Step(
                way(fromLeft, toLeft), way(fromRight, toRight), height(fromLeft, toLeft), height(fromRight, toRight),
            )
        }
    }
}

/** [size] 1 is as large as wanted, [way] 1 is the same direction, [off] is how much too high or low. */
class Match(val size: Float, val way: Float, val off: Float)
