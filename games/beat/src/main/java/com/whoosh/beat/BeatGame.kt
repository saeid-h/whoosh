package com.whoosh.beat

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

class BeatGame : Game {
    override val title = R.string.beat_title
    override val needsSong get() = true
    override val colour = Tokens.PAINT[5]

    override fun drawCard(kit: Kit, at: Vec2, size: Float, time: Float) {
        kit.painter.burst(at, size * 1.15f, colour, turn = -time * 0.15f)
        // Two drums take turns.
        val beat = abs(sin(time * 3f))
        drum(kit, at + Vec2(-size * 0.32f, size * 0.12f), size * (0.34f + 0.06f * beat), Tokens.LEFT, false)
        drum(kit, at + Vec2(size * 0.34f, -size * 0.10f), size * (0.40f - 0.06f * beat), Tokens.RIGHT, true)
    }

    override fun start(kit: Kit, level: Level, people: Int, seed: Int, song: Song?): GameRound {
        val chosen = checkNotNull(song)
        val map = checkNotNull(kit.shelf.beats(chosen))
        val part = Patterns.part(map, level)
        val notes = Patterns.notes(map, part, level, people, Random(seed))
        return BeatScene(kit, chosen, map, part, BeatRound(notes, part.to, level, people), level, seed)
    }

    override fun release() = Unit
}

/** A pad: round for the left hand, pointed for the right, like the hands' own marks. */
internal fun drum(kit: Kit, at: Vec2, radius: Float, tint: Int, right: Boolean) {
    val p = kit.painter
    if (right) {
        p.diamond(at, radius * 1.22f, Tokens.INK)
        p.diamond(at, radius * 1.10f, tint)
        p.diamond(at, radius * 0.72f, Tokens.PAPER)
        p.diamond(at, radius * 0.34f, tint)
    } else {
        p.disc(at, radius * 1.05f, Tokens.INK)
        p.disc(at, radius * 0.95f, tint)
        p.disc(at, radius * 0.62f, Tokens.PAPER)
        p.disc(at, radius * 0.28f, tint)
    }
}
