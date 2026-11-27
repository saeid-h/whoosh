package com.whoosh.bop

import com.whoosh.audio.Song
import com.whoosh.game.Level
import com.whoosh.game.Side
import com.whoosh.game.Vec2
import com.whoosh.render.Mesh
import com.whoosh.render.Packed
import com.whoosh.render.Solid
import com.whoosh.render.Solids
import com.whoosh.render.Turn
import com.whoosh.render.Vec3
import com.whoosh.ui.Game
import com.whoosh.ui.GameRound
import com.whoosh.ui.Hero
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import kotlin.math.sin
import kotlin.random.Random

class BopGame : Game {
    override val title = R.string.bop_title
    override val colour = Tokens.PAINT[1]

    // Made on first use: solids need the drawing thread.
    private val balloons = HashMap<Int, Solid>()
    private var giant: Solid? = null

    internal fun balloon(paint: Int): Solid = balloons.getOrPut(paint) { Solid(Packed(shape(Tokens.PAINT[paint]))) }

    internal fun giant(): Solid = giant ?: Solid(Packed(shape(BLOT))).also { giant = it }

    override fun drawCard(kit: Kit, at: Vec2, size: Float, time: Float) {
        kit.painter.burst(at, size * 1.15f, colour, turn = time * 0.15f)
        kit.painter.flush()
        val bop = sin(time * 3f).coerceAtLeast(0f)
        kit.toon.begin()
        for ((i, spot) in CARD.withIndex()) {
            val r = size * 0.3f * (1f + 0.1f * bop * i)
            kit.toon.draw(balloon(PAINTS[i]), at + spot * size, r, Turn.about(Vec3(0f, 0f, 1f), sin(time + i) * 0.15f))
        }
        kit.toon.end()
        kit.painter.glove(Hero.LION.suit, Side.RIGHT, at + Vec2(size * (0.1f + 0.15f * bop), size * 0.45f), Vec2(1f, -0.6f), size * 0.22f)
    }

    override fun start(kit: Kit, level: Level, people: Int, seed: Int, song: Song?): GameRound =
        BopScene(this, kit, BopRound(level, people, Random(seed), kit.delayS()), people, seed)

    override fun release() {
        balloons.values.forEach { it.release() }
        balloons.clear()
        giant?.release()
        giant = null
    }

    private companion object {
        /** Blot's own colour, for the giant. */
        const val BLOT = 0xFF5B3F8C.toInt()
        val CARD = listOf(Vec2(-0.42f, -0.1f), Vec2(0.38f, -0.32f), Vec2(0.02f, 0.05f))
        val PAINTS = listOf(4, 2, 0)

        /** A balloon a little wider at the top, with a knot. A mesh unit is its radius; y up. */
        fun shape(colour: Int): Mesh {
            val body = Solids.ball(shape = { d ->
                val wide = 0.94f + 0.06f * d.y
                Vec3(d.x * wide, d.y * 1.1f, d.z * wide)
            }) { colour }
            val knot = Solids.ball(8, 8, { Vec3(it.x * 0.12f, -1.14f + it.y * 0.1f, it.z * 0.12f) }) { colour }
            return Mesh(body.vertices + knot.vertices)
        }
    }
}
