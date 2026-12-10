package com.whoosh.freeze

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Point
import com.whoosh.game.Vec2

/** Someone in [pose] with shoulders [size] wide between them at [at]; [unseen] joints are not seen. */
fun dancer(pose: Pose, at: Vec2 = Vec2(0.9f, 0.4f), size: Float = 0.2f, vararg unseen: Int): Body {
    val shape = bodyOf(pose)
    return Body(shape.points.mapIndexed { i, p -> Point(at + p.at * size, if (i in unseen) 0.1f else 1f) })
}

/** Standing with the arms hanging. */
val resting = Pose(Arm(-80f, -85f), Arm(-80f, -85f))

/** Turns [pose] by [degrees] everywhere. */
fun Pose.turned(degrees: Float) = Pose(
    Arm(left.upper + degrees, left.fore + degrees), Arm(right.upper + degrees, right.fore + degrees), lean,
)

fun player(slot: Int, body: Body) = Player(slot, body, null, null)

val WRISTS = intArrayOf(Joint.LEFT_WRIST, Joint.RIGHT_WRIST)
