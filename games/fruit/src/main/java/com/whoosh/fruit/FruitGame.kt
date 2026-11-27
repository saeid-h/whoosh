package com.whoosh.fruit

import com.whoosh.audio.Song
import com.whoosh.game.Level
import com.whoosh.game.Vec2
import com.whoosh.render.Packed
import com.whoosh.render.Solid
import com.whoosh.render.Turn
import com.whoosh.render.Vec3
import com.whoosh.ui.Game
import com.whoosh.ui.GameRound
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.random.Random

class FruitGame : Game {
    override val title = R.string.fruit_title
    override val colour = Tokens.PAINT[4]

    /** Cutting takes longer than a frame may; it happens beside the drawing. */
    internal val cutter: ExecutorService = Executors.newSingleThreadExecutor()

    private val solids = HashMap<Kind, Solid>()

    /** Made on first use: solids need the drawing thread. */
    internal fun solid(kind: Kind): Solid =
        solids.getOrPut(if (kind == Kind.GIANT) Kind.WATERMELON else kind) {
            Solid(Packed(checkNotNull(Looks.of(kind)).mesh))
        }

    override fun drawCard(kit: Kit, at: Vec2, size: Float, time: Float) {
        kit.painter.burst(at, size * 1.15f, colour, turn = time * 0.15f)
        kit.painter.flush()
        kit.toon.begin()
        CARD.forEachIndexed { i, kind ->
            val turn = Turn.about(Vec3(0.3f, 1f, 0.2f * i), time * (0.8f + 0.2f * i) + i)
            kit.toon.draw(solid(kind), at + SPOTS[i] * size, size * 0.36f, turn)
        }
        kit.toon.end()
    }

    override fun start(kit: Kit, level: Level, people: Int, seed: Int, song: Song?): GameRound =
        FruitScene(this, kit, FruitRound(level, people, Random(seed), kit.delayS()), people, seed)

    override fun release() {
        cutter.shutdown()
        solids.values.forEach { it.release() }
        solids.clear()
    }

    private companion object {
        val CARD = listOf(Kind.WATERMELON, Kind.ORANGE, Kind.STAR)
        val SPOTS = listOf(Vec2(-0.36f, 0.12f), Vec2(0.40f, 0.18f), Vec2(0.04f, -0.36f))
    }
}
