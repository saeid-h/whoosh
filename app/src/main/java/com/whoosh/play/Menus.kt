package com.whoosh.play

import com.whoosh.audio.Line
import com.whoosh.audio.Mood
import com.whoosh.audio.Sfx
import com.whoosh.audio.Song
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.render.Painter
import com.whoosh.ui.AutoChoice
import com.whoosh.ui.Game
import com.whoosh.ui.HoldTimer
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.hand
import com.whoosh.ui.heart
import com.whoosh.ui.pop
import com.whoosh.ui.star

fun drawHands(painter: Painter, players: List<Player>) {
    for (p in players) for (h in p.hands) painter.hand(h.side, h.at, p.body.scale * 0.2f)
}

/**
 * Where choices stand: always the same places, never where the player happens to be, so that a menu
 * does not move. All of them are at shoulder height or above, where raised hands are; the framing
 * leaves room for the arms above the head, and a hand hanging down would choose by accident.
 */
object Spots {
    /** Above the head. */
    const val HIGH = 0.17f

    /** Shoulder height: no choice stands lower. */
    const val LEVEL = 0.45f

    /** Four across, from the middle. */
    val FOUR = floatArrayOf(-0.57f, -0.19f, 0.19f, 0.57f)

    /** Up to four across, from the middle, as far apart as [FOUR]: fewer stay in the middle. */
    fun row(count: Int): List<Float> = List(count) { (it - (count - 1) / 2f) * (FOUR[1] - FOUR[0]) }

    /** Above the head and between the middle ones below: the comic book, and a page arrow beside it. */
    const val BESIDE = 0.38f

    /** Above the head for a full-size target, which needs a little more room from the top than the book. */
    const val ABOVE = 0.18f

    /** Two across, from the middle. */
    const val TWO = 0.30f

    fun at(fromMiddle: Float, y: Float) = Vec2(Stage.WIDTH / 2 + fromMiddle, y)
}

/** A choice among pictures, by holding a hand on one or by touching the phone. */
abstract class Menu : Screen {
    protected class Item(
        val at: Vec2,
        val radius: Float,
        val draw: (Stagehand, Vec2) -> Unit,
        /** How the phone remote shows it: the colour it has on the stage, and a word or sign. */
        val tint: Int = Tokens.QUIET,
        val label: String? = null,
        val choose: (Stagehand) -> Unit,
    ) {
        val timer = HoldTimer()
    }

    private var items = emptyList<Item>()
    private var remote = emptyList<Target>()
    private var fallback: Int? = null
    private val auto = AutoChoice()

    protected abstract fun items(hand: Stagehand): List<Item>

    /** Whose hands choose. */
    protected open fun who(players: List<Player>) = players

    /** The item that chooses itself when nobody chooses; null waits for a real choice. */
    protected open fun default(hand: Stagehand): Int? = null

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
        fallback = default(hand)
        remote = items.map { Target(it.at, it.radius, it.tint, it.label) }
    }

    override fun targets() = remote

    override fun update(
        hand: Stagehand, dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long, tap: Vec2?,
    ) {
        val choosing = who(players)
        choosing.firstOrNull()?.let { latest = it }
        val hands = choosing.flatMap { p -> p.hands.map { it.at } }
        val now = items.indexOfFirst { item -> item.timer.part > 0f }.takeIf { it >= 0 }
        if (now != over) {
            over = now
            hovered(hand, now)
        }
        for (item in items) {
            val touched = tap != null && (tap - item.at).length <= item.radius * 1.2f
            if (item.timer.update(dt, hands, item.at, item.radius * 1.1f) || touched) {
                hand.kit.sounds.play(Sfx.CHOOSE)
                return item.choose(hand)
            }
        }
        val chosen = fallback ?: return
        if (auto.update(dt, choosing.isNotEmpty(), deciding = now != null)) {
            hand.kit.sounds.play(Sfx.CHOOSE)
            items[chosen].choose(hand)
        }
    }

    override fun draw(hand: Stagehand, players: List<Player>) {
        drawExtra(hand, players)
        items.forEachIndexed { i, item ->
            val at = item.at
            item.draw(hand, at)
            if (item.timer.part > 0f) {
                hand.kit.painter.ring(at, item.radius * 1.18f, 0.034f, Tokens.INK)
                hand.kit.painter.ring(at, item.radius * 1.18f, 0.02f, Tokens.GOOD, item.timer.part)
            } else if (i == fallback && auto.part > 0f) {
                // The time left, shrinking: this one comes next unless someone chooses.
                hand.kit.painter.ring(at, item.radius * 1.3f, 0.026f, Tokens.INK)
                hand.kit.painter.ring(at, item.radius * 1.3f, 0.014f, Tokens.PAPER, 1f - auto.part)
            }
        }
        drawHands(hand.kit.painter, players)
    }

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

/** What will be played. [people] is one, two, or [PARTY]. */
data class Plan(val game: Game, val people: Int = 1, val level: Level = Level.KID, val song: Song? = null)

/** A party: up to four players, who come and go as they like (ADR 0013). */
const val PARTY = 4

/**
 * The family of games, four to a page: more would not fit in one row at shoulder height. An arrow above
 * the head turns the page.
 */
class Hub(private val page: Int = 0) : Menu() {
    // The camera stays as it is: after two players it is still turned round, until one is chosen.
    override fun enter(hand: Stagehand) {
        hand.music(Mood.HUB)
        if (page == 0) hand.kit.voice.say(Line.WELCOME)
        super.enter(hand)
    }

    override fun items(hand: Stagehand): List<Item> {
        // Above the head, for a raised hand.
        val book = Item(Spots.at(0f, Spots.HIGH), BOOK, { h, at ->
            disc(h, at, BOOK, Tokens.PAINT[2])
            val k = BOOK / 0.11f
            for (side in listOf(-1f, 1f)) {
                h.kit.painter.rect(at.x + (if (side < 0) -0.074f else 0.003f) * k, at.y - 0.055f * k, 0.071f * k, 0.11f * k, Tokens.INK)
                h.kit.painter.rect(at.x + (if (side < 0) -0.068f else 0.009f) * k, at.y - 0.049f * k, 0.059f * k, 0.098f * k, Tokens.PAPER)
            }
        }, Tokens.PAINT[2], BOOK_SIGN) { it.go(BookScreen()) }
        // One row at shoulder height: a second row would be down at the waist. The outer cards may
        // take a step.
        val pages = hand.games.chunked(PER_PAGE)
        val shown = pages[page % pages.size]
        val row = Spots.row(shown.size)
        val cards = shown.mapIndexed { i, game ->
            Item(Spots.at(row[i], Spots.LEVEL), CARD, { h, at ->
                game.drawCard(h.kit, at, CARD, h.now)
                h.kit.say(h.title(game.title), at + Vec2(0f, CARD + 0.045f), TITLE)
            }, game.colour, hand.title(game.title)) { it.go(HowMany(Plan(game))) }
        }
        if (pages.size < 2) return cards + book
        val turn = Item(Spots.at(Spots.BESIDE, Spots.HIGH), ARROW, { h, at ->
            disc(h, at, ARROW, Tokens.PAINT[3])
            h.kit.painter.triangle(at + Vec2(-0.03f, -0.045f), at + Vec2(0.05f, 0f), at + Vec2(-0.03f, 0.045f), Tokens.PAPER)
        }, Tokens.PAINT[3], NEXT_SIGN) { it.go(Hub((page + 1) % pages.size)) }
        return cards + book + turn
    }

    private companion object {
        const val PER_PAGE = 4
        const val CARD = 0.14f
        const val BOOK = 0.1f
        const val ARROW = 0.085f
        const val TITLE = 0.07f
    }
}

/** Signs on the phone remote, the same in every language. */
const val BOOK_SIGN = "📖"
const val HOME_SIGN = "⌂"
const val AGAIN_SIGN = "↻"
const val NEXT_SIGN = "▶"
const val PAUSE_SIGN = "II"
const val PARTY_SIGN = "🎉"

class HowMany(private val plan: Plan) : Menu() {
    override fun enter(hand: Stagehand) {
        hand.kit.voice.say(Line.HOW_MANY, matters = true)
        super.enter(hand)
    }

    // One and two beside the body; the party above the head, hands up. Three in a row would put the
    // middle one over the face of a child standing in the middle.
    override fun items(hand: Stagehand): List<Item> {
        return listOf(
            Item(Spots.at(-Spots.TWO, Spots.LEVEL), Tokens.TARGET, { h, at ->
                disc(h, at, Tokens.TARGET, Tokens.PAINT[4])
                person(h, at, 0.13f, Tokens.P1)
            }, Tokens.PAINT[4], "1") { choose(it, 1) },
            Item(Spots.at(Spots.TWO, Spots.LEVEL), Tokens.TARGET, { h, at ->
                disc(h, at, Tokens.TARGET, Tokens.PAINT[3])
                person(h, at - Vec2(0.055f, 0f), 0.11f, Tokens.P1)
                person(h, at + Vec2(0.055f, 0f), 0.11f, Tokens.P2)
            }, Tokens.PAINT[3], "2") { choose(it, 2) },
            // A crowd: two behind, two in front.
            Item(Spots.at(0f, Spots.ABOVE), Tokens.TARGET, { h, at ->
                disc(h, at, Tokens.TARGET, Tokens.PAINT[1])
                person(h, at + Vec2(-0.04f, -0.035f), 0.08f, Tokens.P3)
                person(h, at + Vec2(0.04f, -0.035f), 0.08f, Tokens.P4)
                person(h, at + Vec2(-0.05f, 0.03f), 0.09f, Tokens.P1)
                person(h, at + Vec2(0.05f, 0.03f), 0.09f, Tokens.P2)
            }, Tokens.PAINT[1], PARTY_SIGN) { choose(it, PARTY) },
        )
    }

    override fun default(hand: Stagehand) = COUNTS.indexOf(hand.lastPeople).takeIf { it >= 0 }

    private fun choose(hand: Stagehand, people: Int) {
        hand.lastPeople = people
        hand.go(Difficulty(plan.copy(people = people)))
    }

    private companion object {
        val COUNTS = listOf(1, 2, PARTY)
    }
}

class Difficulty(private val plan: Plan) : Menu() {
    /** A party keeps each slot's own hero: four turns at picking would keep everybody waiting. */
    private fun next(hand: Stagehand, level: Level) {
        hand.lastLevel = level
        val chosen = plan.copy(level = level)
        hand.go(if (chosen.people == PARTY) afterHeroes(chosen) else PickHero(chosen))
    }

    override fun default(hand: Stagehand) = hand.lastLevel.ordinal

    override fun enter(hand: Stagehand) {
        hand.kit.voice.say(Line.KID_OR_HERO, matters = true)
        super.enter(hand)
    }

    override fun items(hand: Stagehand) = listOf(
        Item(Spots.at(-Spots.TWO, Spots.LEVEL), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[2])
            h.kit.painter.star(at, 0.075f, Tokens.PAPER)
        }, Tokens.PAINT[2], "★") { next(it, Level.KID) },
        Item(Spots.at(Spots.TWO, Spots.LEVEL), Tokens.TARGET, { h, at ->
            h.kit.painter.burst(at, Tokens.TARGET * 1.15f, Tokens.P1)
            repeat(3) { i -> h.kit.painter.heart(at + Vec2((i - 1) * 0.07f, 0f), 0.024f, Tokens.PAPER) }
        }, Tokens.P1, "♥♥♥") { next(it, Level.HERO) },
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
        Item(Spots.at(-AGAIN_HOME, Spots.LEVEL), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[3])
            h.kit.painter.ring(at, 0.06f, 0.026f, Tokens.PAPER, 0.8f)
            h.kit.painter.triangle(at + Vec2(-0.095f, -0.03f), at + Vec2(-0.02f, -0.03f), at + Vec2(-0.06f, -0.085f), Tokens.PAPER)
        }, Tokens.PAINT[3], AGAIN_SIGN) { it.go(if (plan.game.needsSong) PickSong(plan) else StepIn(plan)) },
        Item(Spots.at(AGAIN_HOME, Spots.LEVEL), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, Tokens.PAINT[4])
            home(h, at)
        }, Tokens.PAINT[4], HOME_SIGN) { it.go(Hub()) },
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
        // Up on the left, off the faces and clear of the two choices below it.
        hand.comic.draw(hand.kit, Book.current(before), Vec2(0.32f, 0.21f), 0.46f, shown, hand.now)
        repeat(3) { i ->
            val at = Vec2(Stage.WIDTH - 0.62f + i * 0.22f, 0.2f)
            val grow = if (i < told) pop(age - i * STAR_S - 0.3f) else 1f
            hand.kit.painter.star(at, 0.1f * grow, if (i < told) Tokens.GOOD else Tokens.QUIET)
        }
    }

    private companion object {
        const val CALM_S = 2.2f
        const val STAR_S = 0.45f
        const val AGAIN_HOME = 0.2f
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
