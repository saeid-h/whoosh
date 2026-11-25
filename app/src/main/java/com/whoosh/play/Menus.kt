package com.whoosh.play

import com.whoosh.audio.Line
import com.whoosh.audio.Mood
import com.whoosh.audio.Sfx
import com.whoosh.audio.Song
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.render.Painter
import com.whoosh.ui.Game
import com.whoosh.ui.HoldTimer
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.heart
import com.whoosh.ui.pop
import com.whoosh.ui.star

fun drawHand(painter: Painter, side: Side, at: Vec2, width: Float) {
    if (side == Side.LEFT) {
        painter.disc(at, width, Tokens.INK)
        painter.disc(at, width * 0.72f, Tokens.LEFT)
    } else {
        painter.diamond(at, width * 1.3f, Tokens.INK)
        painter.diamond(at, width * 0.95f, Tokens.RIGHT)
    }
}

fun drawHands(painter: Painter, players: List<Player>) {
    for (p in players) for (h in p.hands) drawHand(painter, h.side, h.at, p.body.scale * 0.2f)
}

/** A choice among pictures, by holding a hand on one or by touching the phone. */
abstract class Menu : Screen {
    protected class Item(
        val offset: Vec2,
        val radius: Float,
        val draw: (Stagehand, Vec2) -> Unit,
        val choose: (Stagehand) -> Unit,
    ) {
        val timer = HoldTimer()
    }

    private var items = emptyList<Item>()
    private var middle = Vec2(Stage.WIDTH / 2, 0.46f)
    private var placed = false

    protected abstract fun items(hand: Stagehand): List<Item>

    /** Whose hands choose, and around whom the choices stand. */
    protected open fun who(players: List<Player>) = players

    /** A place for the choices that does not depend on the player. */
    protected open val fixed: Vec2? = null

    /** Which item a hand is on, whenever that changes. */
    protected open fun hovered(hand: Stagehand, index: Int?) = Unit

    /** The player choosing, for drawings that copy them. */
    protected var latest: Player? = null
        private set

    private var over: Int? = null

    protected open fun drawExtra(hand: Stagehand, players: List<Player>) = Unit

    override fun enter(hand: Stagehand) {
        hand.kit.paint.clear()
        items = items(hand)
    }

    override fun update(
        hand: Stagehand, dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long, tap: Vec2?,
    ) {
        val choosing = who(players)
        choosing.firstOrNull()?.let { latest = it }
        place(choosing)
        val hands = choosing.flatMap { p -> p.hands.map { it.at } }
        val now = items.indexOfFirst { item -> item.timer.part > 0f }.takeIf { it >= 0 }
        if (now != over) {
            over = now
            hovered(hand, now)
        }
        for (item in items) {
            val at = at(item)
            val touched = tap != null && (tap - at).length <= item.radius * 1.2f
            if (item.timer.update(dt, hands, at, item.radius * 1.1f) || touched) {
                hand.kit.sounds.play(Sfx.CHOOSE)
                return item.choose(hand)
            }
        }
    }

    override fun draw(hand: Stagehand, players: List<Player>) {
        drawExtra(hand, players)
        for (item in items) {
            val at = at(item)
            item.draw(hand, at)
            if (item.timer.part > 0f) {
                hand.kit.painter.ring(at, item.radius * 1.18f, 0.034f, Tokens.INK)
                hand.kit.painter.ring(at, item.radius * 1.18f, 0.02f, Tokens.GOOD, item.timer.part)
            }
        }
        drawHands(hand.kit.painter, players)
    }

    /**
     * Once, around the first player, so that a child reaches everything without stepping. It then
     * stays put: targets that follow the body cannot be pointed at.
     */
    private fun place(players: List<Player>) {
        fixed?.let {
            middle = it
            placed = true
        }
        if (placed) return
        val body = players.firstOrNull()?.body ?: return
        placed = true
        val wide = items.maxOf { kotlin.math.abs(it.offset.x) + it.radius } + 0.05f
        val low = items.maxOf { it.offset.y + it.radius } + 0.1f
        middle = Vec2(
            body.shoulders.x.coerceIn(wide.coerceAtMost(Stage.WIDTH / 2), (Stage.WIDTH - wide).coerceAtLeast(Stage.WIDTH / 2)),
            (body.shoulders.y - 0.08f).coerceIn(0.36f, (1f - low).coerceAtLeast(0.36f)),
        )
    }

    private fun at(item: Item) = middle + item.offset

    protected fun disc(hand: Stagehand, at: Vec2, radius: Float, colour: Int) {
        hand.kit.painter.disc(at, radius + 0.012f, Tokens.INK)
        hand.kit.painter.disc(at, radius, colour)
    }

    protected fun home(hand: Stagehand, at: Vec2, size: Float = 1f) {
        val p = hand.kit.painter
        p.triangle(at + Vec2(-0.085f, -0.005f) * size, at + Vec2(0.085f, -0.005f) * size, at + Vec2(0f, -0.085f) * size, Tokens.PAPER)
        p.rect(at.x - 0.055f * size, at.y - 0.01f * size, 0.11f * size, 0.075f * size, Tokens.PAPER)
    }

    /** A simple person: how many will play. */
    protected fun person(hand: Stagehand, at: Vec2, size: Float, colour: Int) {
        for ((grow, tint) in listOf(0.016f to Tokens.INK, 0f to colour)) {
            hand.kit.painter.disc(at - Vec2(0f, size * 0.55f), size * 0.30f + grow, tint)
            hand.kit.painter.stick(at - Vec2(0f, size * 0.02f), at + Vec2(0f, size * 0.45f), size * 0.5f + grow * 2, tint)
        }
    }
}

/** What will be played. */
data class Plan(val game: Game, val people: Int = 1, val level: Level = Level.KID, val song: Song? = null)

/** The family of games. */
class Hub : Menu() {
    override fun enter(hand: Stagehand) {
        hand.setPeople(1)
        hand.music(Mood.HUB)
        hand.kit.voice.say(Line.WELCOME)
        super.enter(hand)
    }

    override fun items(hand: Stagehand): List<Item> {
        val games = hand.games
        val book = Item(Vec2(0f, 0.36f), 0.085f, { h, at ->
            disc(h, at, 0.085f, Tokens.PAINT[2])
            for (side in listOf(-1f, 1f)) {
                h.kit.painter.rect(at.x + (if (side < 0) -0.056f else 0.004f), at.y - 0.042f, 0.052f, 0.08f, Tokens.INK)
                h.kit.painter.rect(at.x + (if (side < 0) -0.051f else 0.009f), at.y - 0.037f, 0.042f, 0.07f, Tokens.PAPER)
            }
        }) { it.go(BookScreen()) }
        return games.mapIndexed { i, game ->
            // A single card stands beside the player, so that it does not hide them.
            val x = if (games.size == 1) 0.38f else (i - (games.size - 1) / 2f) * 0.6f
            Item(Vec2(x, 0f), 0.19f, { h, at ->
                game.drawCard(h.kit, at, 0.19f, h.now)
                h.kit.say(h.title(game.title), at + Vec2(0f, 0.25f), 0.11f)
            }) { it.go(HowMany(Plan(game))) }
        } + book
    }
}

class HowMany(private val plan: Plan) : Menu() {
    override fun enter(hand: Stagehand) {
        hand.kit.voice.say(Line.HOW_MANY, matters = true)
        super.enter(hand)
    }

    override fun items(hand: Stagehand) = listOf(
        Item(Vec2(-0.30f, 0f), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[4])
            person(h, at, 0.13f, Tokens.P1)
        }) { it.go(Difficulty(plan.copy(people = 1))) },
        Item(Vec2(0.30f, 0f), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[3])
            person(h, at - Vec2(0.055f, 0f), 0.11f, Tokens.P1)
            person(h, at + Vec2(0.055f, 0f), 0.11f, Tokens.P2)
        }) { it.go(Difficulty(plan.copy(people = 2))) },
    )
}

class Difficulty(private val plan: Plan) : Menu() {
    private fun next(level: Level): Screen =
        PickHero(plan.copy(level = level))

    override fun enter(hand: Stagehand) {
        hand.kit.voice.say(Line.KID_OR_HERO, matters = true)
        super.enter(hand)
    }

    override fun items(hand: Stagehand) = listOf(
        Item(Vec2(-0.30f, 0f), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[2])
            h.kit.painter.star(at, 0.075f, Tokens.PAPER)
        }) { it.go(next(Level.KID)) },
        Item(Vec2(0.30f, 0f), Tokens.TARGET, { h, at ->
            h.kit.painter.burst(at, Tokens.TARGET * 1.15f, Tokens.P1)
            repeat(3) { i -> h.kit.painter.heart(at + Vec2((i - 1) * 0.07f, 0f), 0.024f, Tokens.PAPER) }
        }) { it.go(next(Level.HERO)) },
    )
}

/** After a round: stars, the picture they colour in, then again or home. */
class Result(private val plan: Plan, private val stars: Int) : Menu() {
    private var age = 0f
    private var told = 0
    private var before = 0
    private var shown = 0f
    private var announced = false

    override fun enter(hand: Stagehand) {
        before = hand.progress.add(stars)
        shown = Book.colour(Book.current(before), before)
        hand.music(Mood.RESULT)
        super.enter(hand)
    }

    override fun items(hand: Stagehand) = listOf(
        Item(Vec2(-0.42f, 0.2f), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[3])
            h.kit.painter.ring(at, 0.06f, 0.026f, Tokens.PAPER, 0.8f)
            h.kit.painter.triangle(at + Vec2(-0.095f, -0.03f), at + Vec2(-0.02f, -0.03f), at + Vec2(-0.06f, -0.085f), Tokens.PAPER)
        }) { it.go(if (plan.game.needsSong) PickSong(plan) else StepIn(plan)) },
        Item(Vec2(0.42f, 0.2f), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[4])
            home(h, at)
        }) { it.go(Hub()) },
    )

    override fun update(
        hand: Stagehand, dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long, tap: Vec2?,
    ) {
        age += dt
        if (age > told * STAR_S + 0.3f && told < stars) {
            told++
            hand.kit.sounds.play(Sfx.STAR, 1f, 0.8f + told * 0.15f)
            if (told == stars) hand.kit.voice.say(listOf(Line.STAR_1, Line.STAR_2, Line.STAR_3)[stars - 1], matters = true)
        }
        if (age > CALM_S) {
            val goal = Book.colour(Book.current(before), before + stars)
            shown += (goal - shown) * (dt * 2f).coerceAtMost(1f)
            if (!announced) announce(hand)
            // The hands are still swinging; nothing may be chosen before the stars are in.
            super.update(hand, dt, players, fresh, timeNs, tap)
        }
    }

    private fun announce(hand: Stagehand) {
        announced = true
        Book.finished(before, before + stars) ?: return
        hand.kit.sounds.play(Sfx.SUPER)
        val full = before + stars >= Book.STARS
        hand.kit.voice.say(if (full) Line.BOOK_DONE else Line.NEW_PICTURE, matters = true)
    }

    override fun drawExtra(hand: Stagehand, players: List<Player>) {
        // Beside the middle, so that it stays off the faces; the first player stands in the middle.
        hand.comic.draw(hand.kit, Book.current(before), Vec2(0.36f, 0.27f), 0.56f, shown, hand.now)
        repeat(3) { i ->
            val at = Vec2(Stage.WIDTH - 0.62f + i * 0.22f, 0.2f)
            val grow = if (i < told) pop(age - i * STAR_S - 0.3f) else 1f
            hand.kit.painter.star(at, 0.1f * grow, if (i < told) Tokens.GOOD else Tokens.QUIET)
        }
    }

    private companion object {
        const val CALM_S = 2.2f
        const val STAR_S = 0.45f
    }
}

/** A phone turning round: the rear camera must face the players. */
fun drawTurnPhone(hand: Stagehand, time: Float) {
    val painter = hand.kit.painter
    val middle = Vec2(Stage.WIDTH / 2, 0.42f)
    val face = kotlin.math.cos(time * 2f)
    val half = 0.20f * kotlin.math.abs(face) + 0.02f
    painter.rect(middle.x - half - 0.015f, middle.y - 0.125f, half * 2 + 0.03f, 0.25f, Tokens.INK)
    painter.rect(middle.x - half, middle.y - 0.11f, half * 2, 0.22f, if (face > 0) Tokens.PAINT[4] else Tokens.QUIET)
    if (face < -0.2f) painter.disc(middle + Vec2(half * 0.6f, -0.05f), 0.03f, Tokens.INK)
    painter.ring(middle, 0.32f, 0.03f, Tokens.INK, 0.8f)
    painter.ring(middle, 0.32f, 0.018f, Tokens.GOOD, 0.8f)
}
