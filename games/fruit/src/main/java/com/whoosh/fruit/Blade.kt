package com.whoosh.fruit

import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Vec2

/** A toy sword that goes on where the forearm ends. Lengths in shoulder widths. */
object Blade {
    private const val LONG = 0.95f
    private const val SUPER = 1.35f

    /** Half of its thickness, for hits. */
    const val THICK = 0.10f

    /** A forearm seen from the side is about this long; one that points at the camera looks shorter. */
    private const val FOREARM = 0.7f
    private const val MIN_SEEN = 0.4f

    /** The tip. A sword that points at the camera looks short, like the arm does. */
    fun tip(player: Player, hand: Hand, strong: Boolean): Vec2 {
        val left = hand.side == Side.LEFT
        val scale = player.body.scale
        val elbow = player.body[if (left) Joint.LEFT_ELBOW else Joint.RIGHT_ELBOW]
        val start = if (elbow.seen >= MIN_SEEN) elbow else player.body[if (left) Joint.LEFT_SHOULDER else Joint.RIGHT_SHOULDER]
        val arm = hand.at - start.at
        val far = arm.length
        if (far < 1e-4f) return hand.at
        val long = LONG * scale * (if (strong) SUPER else 1f) * (far / (FOREARM * scale)).coerceAtMost(1f)
        return hand.at + arm * (long / far)
    }
}
