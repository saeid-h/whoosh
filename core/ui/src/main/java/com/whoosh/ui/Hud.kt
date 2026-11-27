package com.whoosh.ui

import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.min

/** Score per player, colour won with a star at each step, time left and hearts. */
class Hud(private val kit: Kit, private val steps: List<Float>) {
    fun draw(score: IntArray, colour: Float, shownColour: Float, timeLeft: Float, hearts: Int) {
        val p = kit.painter
        for (slot in score.indices) {
            // In a party, a third and fourth score show once those players have scored.
            if (slot >= 2 && score[slot] == 0) continue
            val at = Vec2(SCORE_X[slot], 0.11f)
            p.disc(at, 0.073f, Tokens.INK)
            p.disc(at, 0.064f, Tokens.player(slot))
            kit.say(score[slot].toString(), at, 0.1f)
        }
        val left = Stage.WIDTH / 2 - BAR / 2
        p.rect(left - 0.008f, 0.052f, BAR + 0.016f, 0.056f, Tokens.INK)
        p.rect(left, 0.06f, BAR, 0.04f, Tokens.PAPER)
        val filled = BAR * shownColour
        Tokens.PAINT.forEachIndexed { i, tint ->
            val from = BAR * i / Tokens.PAINT.size
            val width = min(filled - from, BAR / Tokens.PAINT.size)
            if (width > 0f) p.rect(left + from, 0.06f, width, 0.04f, tint)
        }
        for (step in steps) {
            p.star(Vec2(left + BAR * step, 0.08f), 0.03f, if (colour >= step) Tokens.GOOD else Tokens.QUIET)
        }
        val clock = Vec2(left - 0.075f, 0.08f)
        p.disc(clock, 0.045f, Tokens.INK)
        p.ring(clock, 0.03f, 0.018f, Tokens.PAPER, timeLeft)
        repeat(hearts) { p.heart(Vec2(left + BAR + 0.06f + it * 0.065f, 0.08f), 0.022f, Tokens.P1) }
    }

    private companion object {
        const val BAR = 0.66f

        /** Players 1 and 2 in the corners, 3 and 4 beside them. */
        val SCORE_X = floatArrayOf(0.13f, Stage.WIDTH - 0.13f, 0.29f, Stage.WIDTH - 0.29f)
    }
}
