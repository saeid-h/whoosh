package com.whoosh.run

import com.whoosh.game.Body
import com.whoosh.game.Joint
import kotlin.math.abs
import kotlin.math.min

/** Where a runner is on their path: beside where they stood at the start, or there. */
enum class Lane(val offset: Int) { LEFT(-1), MIDDLE(0), RIGHT(1) }

/** What a runner's body is doing in one picture. */
data class Pose(val jumping: Boolean, val ducking: Boolean, val lane: Lane, val running: Boolean)

/**
 * Reads one player's body, picture by picture. Heights and places are measured in their own shoulder
 * widths against how they stand when still, learnt at the start and slowly after. A tall parent and a
 * small child are therefore judged alike, and a player who drifts is not stuck in a lane.
 */
class Moves {
    private var hipY = Float.NaN
    private var shoulderY = Float.NaN
    private var middleX = Float.NaN
    private var scale = Float.NaN
    private var time = 0f
    private var lane = Lane.MIDDLE
    private var lastStep = 0
    private val steps = ArrayDeque<Float>()

    /** Where the runner stood when still, for drawing their path: middle, shoulder height, shoulder width. */
    val middle: Float get() = middleX
    val shoulders: Float get() = shoulderY
    val size: Float get() = scale

    /** Steps a second while running in place. */
    val cadence: Float get() = steps.size / STEPS_S

    fun update(body: Body, dt: Float): Pose {
        time += dt
        if (scale.isNaN()) learn(body)
        val up = (hipY - body.hips.y) / scale
        val down = (body.shoulders.y - shoulderY) / scale
        val jumping = up > JUMP
        val ducking = !jumping && down > DUCK
        lane = laneOf((body.shoulders.x - middleX) / scale)
        step(body)
        if (!jumping && !ducking) settle(body, dt)
        return Pose(jumping, ducking, lane, steps.size >= RUNNING_STEPS)
    }

    private fun learn(body: Body) {
        hipY = body.hips.y
        shoulderY = body.shoulders.y
        middleX = body.shoulders.x
        scale = body.scale
    }

    /** A lane is entered well past its edge and left only well back, so it does not flicker. */
    private fun laneOf(offset: Float): Lane = when {
        offset < -LANE_IN -> Lane.LEFT
        offset > LANE_IN -> Lane.RIGHT
        abs(offset) < LANE_OUT -> Lane.MIDDLE
        else -> lane
    }

    /** Knees taking turns to be higher are steps; arms pumping count when the knees are not seen. */
    private fun step(body: Body) {
        val (a, b) = if (seen(body, Joint.LEFT_KNEE, Joint.RIGHT_KNEE)) Joint.LEFT_KNEE to Joint.RIGHT_KNEE
        else Joint.LEFT_WRIST to Joint.RIGHT_WRIST
        if (!seen(body, a, b)) return
        val apart = (body[a].at.y - body[b].at.y) / scale
        val now = if (apart > STEP) 1 else if (apart < -STEP) -1 else 0
        if (now != 0 && now != lastStep) {
            if (lastStep != 0) steps.addLast(time)
            lastStep = now
        }
        while (steps.isNotEmpty() && time - steps.first() > STEPS_S) steps.removeFirst()
    }

    /** Standing still again slowly becomes the new way of standing; the middle moves slowest. */
    private fun settle(body: Body, dt: Float) {
        val k = min(1f, dt / HEIGHTS_S)
        hipY += (body.hips.y - hipY) * k
        shoulderY += (body.shoulders.y - shoulderY) * k
        scale += (body.scale - scale) * k
        middleX += (body.shoulders.x - middleX) * min(1f, dt / MIDDLE_S)
    }

    private fun seen(body: Body, a: Int, b: Int) = min(body[a].seen, body[b].seen) >= Body.SEEN

    companion object {
        /** Hips this many shoulder widths above standing: about 10 cm for an adult. */
        const val JUMP = 0.35f

        /** Shoulders this many below standing. */
        const val DUCK = 0.7f
        const val LANE_IN = 1.0f
        const val LANE_OUT = 0.6f

        /** A knee this much above the other counts as a step. */
        const val STEP = 0.15f
        const val STEPS_S = 1f
        const val RUNNING_STEPS = 2
        const val HEIGHTS_S = 3f
        const val MIDDLE_S = 10f
    }
}
