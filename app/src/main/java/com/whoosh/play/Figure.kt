package com.whoosh.play

import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.render.Painter
import com.whoosh.ui.Tokens

private val BONES = listOf(
    Joint.LEFT_SHOULDER to Joint.RIGHT_SHOULDER,
    Joint.LEFT_SHOULDER to Joint.LEFT_ELBOW, Joint.LEFT_ELBOW to Joint.LEFT_WRIST,
    Joint.RIGHT_SHOULDER to Joint.RIGHT_ELBOW, Joint.RIGHT_ELBOW to Joint.RIGHT_WRIST,
    Joint.LEFT_SHOULDER to Joint.LEFT_HIP, Joint.RIGHT_SHOULDER to Joint.RIGHT_HIP,
    Joint.LEFT_HIP to Joint.RIGHT_HIP,
    Joint.LEFT_HIP to Joint.LEFT_KNEE, Joint.LEFT_KNEE to Joint.LEFT_ANKLE,
    Joint.RIGHT_HIP to Joint.RIGHT_KNEE, Joint.RIGHT_KNEE to Joint.RIGHT_ANKLE,
)

/** Stands in for a player when there is no camera picture. */
fun drawFigure(painter: Painter, player: Player) {
    val tint = if (player.slot == 0) Tokens.P1 else Tokens.P2
    val body = player.body
    val size = body.scale
    for ((width, colour) in listOf(0.34f to Tokens.INK, 0.26f to tint)) {
        for ((a, b) in BONES) painter.stick(body[a].at, body[b].at, size * width, colour)
        painter.disc(body[Joint.NOSE].at, size * (0.25f + width / 2), colour)
    }
}
