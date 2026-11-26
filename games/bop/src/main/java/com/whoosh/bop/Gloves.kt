package com.whoosh.bop

import com.whoosh.game.Side
import com.whoosh.game.Vec2
import com.whoosh.render.Painter
import com.whoosh.ui.Tokens
import com.whoosh.ui.hand

/**
 * A round boxing glove in the hero's suit colour, pointing along [forearm], with the hand's mark on its
 * back so left and right stay as in every game. [r] is its radius.
 */
fun Painter.glove(suit: Int, side: Side, at: Vec2, forearm: Vec2, r: Float) {
    val long = forearm.length
    val way = if (long > 1e-4f) forearm * (1f / long) else Vec2(0f, -1f)
    // The thumb is on the inside: towards the body for a hand held up in front.
    val across = Vec2(-way.y, way.x) * (if (side == Side.LEFT) 1f else -1f)
    val middle = at + way * (r * 0.15f)
    val thumb = at + across * (r * 0.75f) - way * (r * 0.05f)
    val cuffFrom = at - way * (r * 1.15f)
    val cuffTo = at - way * (r * 0.6f)
    stick(cuffFrom, cuffTo, r * 1.25f, Tokens.INK)
    disc(middle, r * 1.1f, Tokens.INK)
    disc(thumb, r * 0.48f, Tokens.INK)
    stick(cuffFrom, cuffTo, r * 1.0f, Tokens.PAPER)
    disc(middle, r, suit)
    disc(thumb, r * 0.37f, suit)
    disc(middle - across * (r * 0.4f) + way * (r * 0.35f), r * 0.2f, Tokens.PAPER)
    hand(side, middle - way * (r * 0.1f), r * 0.32f)
}
