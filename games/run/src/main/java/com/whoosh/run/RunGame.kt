package com.whoosh.run

import com.whoosh.audio.Song
import com.whoosh.game.Level
import com.whoosh.game.Vec2
import com.whoosh.ui.Game
import com.whoosh.ui.GameRound
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Run in place down a painted path: jump the hurdles, duck the bars, step round Blot's puddles. */
class RunGame : Game {
    override val title = R.string.run_title
    override val colour = Tokens.PAINT[0]

    /** A runner leaping over a striped hurdle. */
    override fun drawCard(kit: Kit, at: Vec2, size: Float, time: Float) {
        val p = kit.painter
        p.burst(at, size * 1.15f, colour, turn = time * 0.15f)
        val hop = abs(sin(time * 3f)) * size * 0.15f
        val left = at + Vec2(-size * 0.6f, size * 0.45f)
        val right = at + Vec2(size * 0.6f, size * 0.45f)
        p.stick(left, right, size * 0.16f, Tokens.INK)
        repeat(4) { i ->
            val a = left + (right - left) * (i / 4f)
            val b = left + (right - left) * ((i + 1) / 4f)
            p.stick(a, b, size * 0.1f, if (i % 2 == 0) Tokens.PAPER else Tokens.PAINT[2])
        }
        val body = at + Vec2(0f, -size * 0.05f - hop)
        val suit = kit.hero(0).suit
        for ((grow, tint) in listOf(size * 0.04f to Tokens.INK, 0f to suit)) {
            p.disc(body - Vec2(0f, size * 0.32f), size * 0.13f + grow, tint)
            p.stick(body - Vec2(0f, size * 0.18f), body + Vec2(0f, size * 0.12f), size * 0.16f + grow, tint)
            p.stick(body - Vec2(0f, size * 0.12f), body + Vec2(-size * 0.25f, -size * 0.38f), size * 0.07f + grow, tint)
            p.stick(body - Vec2(0f, size * 0.12f), body + Vec2(size * 0.25f, -size * 0.38f), size * 0.07f + grow, tint)
            p.stick(body + Vec2(0f, size * 0.1f), body + Vec2(-size * 0.22f, size * 0.3f), size * 0.08f + grow, tint)
            p.stick(body + Vec2(0f, size * 0.1f), body + Vec2(size * 0.24f, size * 0.22f), size * 0.08f + grow, tint)
        }
    }

    override fun start(kit: Kit, level: Level, people: Int, seed: Int, song: Song?): GameRound =
        RunScene(kit, RunRound(level, people, Random(seed), kit.delayS()), seed)

    override fun release() = Unit
}
