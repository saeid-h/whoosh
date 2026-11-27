package com.whoosh.play

import com.whoosh.audio.Line
import com.whoosh.game.Vec2
import com.whoosh.ui.Tokens

/** Four records at a time, in a row at shoulder height, the family's own songs first. */
class PickSong(private val plan: Plan, private val page: Int = 0) : Menu() {
    override fun enter(hand: Stagehand) {
        hand.music(null)
        if (page == 0) hand.kit.voice.say(Line.PICK_SONG, matters = true)
        super.enter(hand)
        shown(hand).forEach(hand.kit.shelf::prepare)
    }

    private fun shown(hand: Stagehand) = hand.kit.shelf.songs.drop(page * PER_PAGE).take(PER_PAGE)

    override fun items(hand: Stagehand): List<Item> {
        val songs = shown(hand)
        val records = songs.mapIndexed { i, song ->
            val tint = Tokens.PAINT[(page * PER_PAGE + i) % Tokens.PAINT.size]
            Item(Spots.at(Spots.FOUR[i], Spots.LEVEL), RADIUS, { h, at ->
                val gone = h.kit.shelf.hopeless(song)
                record(h, at, RADIUS, if (gone) Tokens.QUIET else tint, if (gone) 0f else h.now)
                val title = if (song.title.length > MAX) song.title.take(MAX - 1) + "…" else song.title
                h.kit.say(title, at + Vec2(0f, RADIUS + 0.05f), 0.06f)
            }, tint, song.title) { if (!it.kit.shelf.hopeless(song)) it.go(StepIn(plan.copy(song = song))) else it.go(PickSong(plan, page)) }
        }
        val pages = (hand.kit.shelf.songs.size + PER_PAGE - 1) / PER_PAGE
        if (pages < 2) return records
        val arrow = Item(Spots.at(0f, Spots.HIGH), 0.085f, { h, at ->
            disc(h, at, 0.085f, Tokens.PAINT[3])
            h.kit.painter.triangle(at + Vec2(-0.03f, -0.045f), at + Vec2(0.05f, 0f), at + Vec2(-0.03f, 0.045f), Tokens.PAPER)
        }, Tokens.PAINT[3], NEXT_SIGN) { it.go(PickSong(plan, (page + 1) % pages)) }
        return records + arrow
    }

    /** The first record on this page that can be played. */
    override fun default(hand: Stagehand) =
        shown(hand).indexOfFirst { !hand.kit.shelf.hopeless(it) }.takeIf { it >= 0 }

    companion object {
        private const val PER_PAGE = 4
        private const val RADIUS = 0.125f
        // Four across leaves room for a shorter title under each record than two across did.
        private const val MAX = 12

        fun record(hand: Stagehand, at: Vec2, radius: Float, tint: Int, time: Float) {
            val p = hand.kit.painter
            p.disc(at, radius + 0.012f, Tokens.PAPER)
            p.disc(at, radius, Tokens.INK)
            for (r in listOf(0.82f, 0.66f)) p.ring(at, radius * r, 0.003f, Tokens.QUIET)
            p.disc(at, radius * 0.44f, tint)
            val spin = Vec2(kotlin.math.cos(time * 3f), kotlin.math.sin(time * 3f))
            p.disc(at + spin * (radius * 0.26f), radius * 0.07f, Tokens.PAPER)
            p.disc(at, radius * 0.07f, Tokens.INK)
        }
    }
}
