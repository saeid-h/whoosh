package com.whoosh.freeze

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Point
import com.whoosh.game.Vec2
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Which way an arm's two parts point, in degrees: 0 straight out to its own side, 90 straight up, -90
 * straight down, 180 across the body. [fore] is the forearm's own direction, not a bend at the elbow.
 */
data class Arm(val upper: Float, val fore: Float)

/**
 * A pose to freeze in, as seen on the stage: [left] is the arm on the left of the picture, [lean] tips the
 * head that way (negative) or the other. Only the arms are judged; the feet are often out of the picture.
 */
data class Pose(val left: Arm, val right: Arm, val lean: Float = 0f) {
    /** The same pose the other way round. */
    fun mirrored() = Pose(right, left, -lean)
}

/** Our own silly poses. [hard] ones come in Hero only; [lopsided] ones also come the other way round. */
enum class Shape(val pose: Pose, val hard: Boolean = false, val lopsided: Boolean = false) {
    /** Arms up and out. */
    STAR(Pose(Arm(45f, 45f), Arm(45f, 45f))),

    /** Arms up, hands together above the head. */
    ROCKET(Pose(Arm(80f, 130f), Arm(80f, 130f))),

    /** Elbows out at the shoulders, fists up. */
    STRONG(Pose(Arm(0f, 90f), Arm(0f, 90f))),

    /** Arms out like wings, tipped. */
    PLANE(Pose(Arm(-30f, -30f), Arm(30f, 30f), lean = 0.2f), lopsided = true),

    /** Arms out, forearms hanging. */
    SCARECROW(Pose(Arm(0f, -90f), Arm(0f, -90f))),

    /** A hand on the hip, the other pointing at the sky. */
    POINT(Pose(Arm(-60f, -150f), Arm(85f, 90f)), lopsided = true),

    /** A hand on the hip, the other the spout, tipping over. */
    TEAPOT(Pose(Arm(-60f, -150f), Arm(20f, 60f), lean = 0.3f), hard = true, lopsided = true),

    /** Both hands on the head. */
    HEAD(Pose(Arm(40f, 160f), Arm(40f, 160f)), hard = true),

    /** One arm high up and out, the other low down and out: steeper than a tipped plane. */
    ZIGZAG(Pose(Arm(70f, 70f), Arm(-70f, -70f)), hard = true, lopsided = true);

    companion object {
        /** Every pose a level may ask for, lopsided ones both ways round. */
        fun of(level: Level): List<Pose> = entries.filter { level == Level.HERO || !it.hard }
            .flatMap { if (it.lopsided) listOf(it.pose, it.pose.mirrored()) else listOf(it.pose) }
    }
}

/** An arm's length in shoulder widths, to the elbow and from it to the wrist. */
const val UPPER = 0.8f
const val FORE = 0.65f

/** Which way [angle] points for an arm on [side] (-1 left, 1 right), y down. */
fun direction(angle: Float, side: Float): Vec2 {
    val a = angle * PI.toFloat() / 180f
    return Vec2(side * cos(a), -sin(a))
}

/** A body in [pose], in shoulder widths from between the shoulders, for a hero figure to strike. */
fun bodyOf(pose: Pose): Body {
    val points = MutableList(Joint.COUNT) { Point(Vec2(0f, 0f), 1f) }
    fun put(joint: Int, at: Vec2) {
        points[joint] = Point(at, 1f)
    }
    val tip = pose.lean
    put(Joint.NOSE, Vec2(tip, -0.82f))
    put(Joint.LEFT_EAR, Vec2(tip - 0.3f, -0.9f))
    put(Joint.RIGHT_EAR, Vec2(tip + 0.3f, -0.9f))
    put(Joint.LEFT_HIP, Vec2(-0.35f, 1.45f))
    put(Joint.RIGHT_HIP, Vec2(0.35f, 1.45f))
    for ((side, arm, joints) in listOf(
        Triple(-1f, pose.left, Triple(Joint.LEFT_SHOULDER, Joint.LEFT_ELBOW, Joint.LEFT_WRIST)),
        Triple(1f, pose.right, Triple(Joint.RIGHT_SHOULDER, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST)),
    )) {
        val shoulder = Vec2(side * 0.5f, 0f)
        val elbow = shoulder + direction(arm.upper, side) * UPPER
        put(joints.first, shoulder)
        put(joints.second, elbow)
        put(joints.third, elbow + direction(arm.fore, side) * FORE)
    }
    return Body(points)
}
