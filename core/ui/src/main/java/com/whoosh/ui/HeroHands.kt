package com.whoosh.ui

import com.whoosh.game.Hand
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.SlashDetector
import com.whoosh.game.Vec2
import com.whoosh.render.Painter
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin

/**
 * The players' hands in a round. The ribbon and the mark say left or right, the same for everybody; what
 * flies off a moving hand belongs to the hero. [calls] is whether a swing makes the hero's sound. [end] is
 * where a trail starts: the hand itself, or the end of what it holds.
 */
class HeroHands(
    private val kit: Kit,
    private val ribbonS: Float,
    private val calls: Boolean,
    private val end: (Player, Hand) -> Vec2 = { _, hand -> hand.at },
) {
    private class Bit(val at: Vec2, val way: Vec2, val size: Float, val index: Int, val hero: Hero, val born: Float)

    private inner class Trail {
        val ribbon = Ribbon(ribbonS)
        val swing = SlashDetector(CALL_SPEED)
        val spacing = Spacing(SPACING)
    }

    private val trails = HashMap<Pair<Int, Side>, Trail>()
    private val called = HashMap<Int, Float>()
    private val bits = ArrayDeque<Bit>()

    /** For each new camera picture. */
    fun follow(players: List<Player>, now: Float) {
        for (player in players) for (side in Side.entries) {
            val hand = if (side == Side.LEFT) player.left else player.right
            val trail = trails.getOrPut(player.slot to side) { Trail() }
            val scale = player.body.scale
            val hero = kit.hero(player.slot)
            val from = hand?.let { end(player, it) }
            trail.ribbon.follow(from, now)
            for ((at, way) in trail.spacing.along(from, scale)) {
                bits += Bit(at, way, scale * SIZE, trail.spacing.count, hero, now)
            }
            if (trail.swing.update(hand, scale) && calls && now - (called[player.slot] ?: -1f) > CALL_GAP_S) {
                called[player.slot] = now
                kit.sounds.play(hero.call, CALL_VOLUME, if (side == Side.LEFT) 0.94f else 1.06f)
            }
        }
    }

    fun draw(players: List<Player>, now: Float, width: (Player) -> Float) {
        while (bits.isNotEmpty() && now - bits.first().born > LIFE_S) bits.removeFirst()
        for (player in players) for (side in Side.entries) {
            trails[player.slot to side]?.ribbon?.draw(kit.painter, width(player), tint(side))
        }
        for (bit in bits) draw(bit, now - bit.born)
    }

    private fun draw(bit: Bit, seconds: Float) {
        val age = seconds / LIFE_S
        // Shrinks away: see-through shapes would show where they overlap.
        val size = bit.size * pop(seconds, 0.1f) * min(1f, (1 - age) * 2.5f)
        val flip = if (bit.index % 2 == 0) 1f else -1f
        val across = Vec2(-bit.way.y, bit.way.x) * flip
        val p = kit.painter
        when (bit.hero) {
            // Tufts of mane, pointing back and out.
            Hero.LION -> {
                val out = (across * 0.7f - bit.way) * size
                val side = Vec2(-out.y, out.x) * 0.55f
                for ((grow, colour) in listOf(1.5f to Tokens.INK, 1f to bit.hero.skin, 0.45f to bit.hero.suit)) {
                    p.triangle(
                        bit.at + (side - out * 0.4f) * grow, bit.at + (side + out * 0.4f) * -grow,
                        bit.at + out * (1.5f * grow), colour,
                    )
                }
            }
            // Feathers that sway as they sink.
            Hero.OWL -> {
                val at = bit.at + Vec2(sin(age * 7 + bit.index) * size * 0.8f, age * size * 3f)
                val lean = sin(age * 7 + bit.index * 1.9f)
                val half = Vec2(cos(lean), sin(lean)) * (size * 1.1f)
                for ((grow, colour) in listOf(1.3f to Tokens.INK, 0.9f to if (flip > 0) bit.hero.skin else Tokens.PAPER)) {
                    p.line(at - half * grow, at, 0f, colour, size * 0.9f * grow)
                    p.line(at, at + half * grow, size * 0.9f * grow, colour, 0f)
                }
            }
            // Square pixels on a grid.
            Hero.ROBOT -> {
                fun snap(v: Float) = round(v / (bit.size * 0.8f)) * bit.size * 0.8f
                val at = Vec2(snap(bit.at.x + across.x * size), snap(bit.at.y + across.y * size))
                for ((grow, colour) in listOf(1.35f to Tokens.INK, 0.9f to if (flip > 0) bit.hero.band else bit.hero.skin)) {
                    val edge = size * grow
                    p.rect(at.x - edge / 2, at.y - edge / 2, edge, edge, colour)
                }
            }
            // Three-toed footprints, left and right.
            Hero.TRICERATOPS -> {
                val at = bit.at + across * (size * 0.5f)
                for ((grow, colour) in listOf(0.16f to Tokens.INK, 0f to bit.hero.skin)) {
                    p.disc(at - bit.way * (size * 0.3f), size * (0.5f + grow), colour)
                    for (toe in -1..1) {
                        val turn = toe * 0.7f
                        val out = Vec2(
                            bit.way.x * cos(turn) - bit.way.y * sin(turn), bit.way.x * sin(turn) + bit.way.y * cos(turn),
                        )
                        p.stick(at, at + out * (size * 0.75f), size * (0.34f + grow * 2), colour)
                    }
                }
            }
        }
    }

    private companion object {
        /** In shoulder widths, like sizes; speeds in those per second. */
        const val SPACING = 0.42f
        const val SIZE = 0.17f
        const val CALL_SPEED = 2.5f
        const val CALL_GAP_S = 0.45f
        const val CALL_VOLUME = 0.35f
        const val LIFE_S = 0.55f

        fun tint(side: Side) = if (side == Side.LEFT) Tokens.LEFT else Tokens.RIGHT
    }
}

/** Marks every so many shoulder widths of a hand's way, however fast it goes. */
internal class Spacing(private val apart: Float) {
    private var last: Vec2? = null
    var count = 0
        private set

    /** Where the new marks are and which way the hand went. [at] is null while the hand is out of sight. */
    fun along(at: Vec2?, scale: Float): List<Pair<Vec2, Vec2>> {
        val from = last
        if (at == null || from == null) {
            last = at
            return emptyList()
        }
        val far = (at - from).length
        val step = apart * scale
        val many = (far / step).toInt()
        // A hand found again somewhere else did not travel there.
        if (many > MOST) {
            last = at
            return emptyList()
        }
        if (many == 0) return emptyList()
        val way = (at - from) * (1 / far)
        val made = List(many) { from + way * (step * (it + 1)) to way }
        last = made.last().first
        count += many
        return made
    }

    private companion object {
        const val MOST = 12
    }
}

/** A hand's mark: round and blue for the left, pointed and orange for the right. */
fun Painter.hand(side: Side, at: Vec2, width: Float) {
    if (side == Side.LEFT) {
        disc(at, width, Tokens.INK)
        disc(at, width * 0.72f, Tokens.LEFT)
    } else {
        diamond(at, width * 1.3f, Tokens.INK)
        diamond(at, width * 0.95f, Tokens.RIGHT)
    }
}
