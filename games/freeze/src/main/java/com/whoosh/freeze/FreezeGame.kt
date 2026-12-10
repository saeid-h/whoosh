package com.whoosh.freeze

import com.whoosh.audio.Song
import com.whoosh.game.Level
import com.whoosh.game.Vec2
import com.whoosh.ui.Game
import com.whoosh.ui.GameRound
import com.whoosh.ui.Hero
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import kotlin.random.Random

/** Dance while the music plays; when it stops, freeze in the hero's pose. */
class FreezeGame : Game {
    override val title = R.string.freeze_title
    override val colour = Tokens.PAINT[2]
    override val needsSong get() = true

    /** A hero who keeps striking a new pose. */
    override fun drawCard(kit: Kit, at: Vec2, size: Float, time: Float) {
        kit.painter.burst(at, size * 1.15f, colour, turn = time * 0.15f)
        val pose = CARD[(time * 0.8f).toInt() % CARD.size]
        kit.figure.draw(kit, Hero.OWL, bodyOf(pose), at + Vec2(0f, size * 0.1f), size * 1.1f)
    }

    override fun start(kit: Kit, level: Level, people: Int, seed: Int, song: Song?): GameRound {
        val chosen = checkNotNull(song)
        val map = checkNotNull(kit.shelf.beats(chosen))
        val round = FreezeRound(level, people, Random(seed))
        // The song plays only while dancing, so it needs to last only as long as the dancing.
        val part = map.part(round.danceSeconds + SPARE_S)
        return FreezeScene(kit, chosen, part, map.beats, round, people, seed)
    }

    override fun release() = Unit

    private companion object {
        const val SPARE_S = 3f
        val CARD = listOf(Shape.STAR.pose, Shape.ROCKET.pose, Shape.STRONG.pose, Shape.POINT.pose)
    }
}
