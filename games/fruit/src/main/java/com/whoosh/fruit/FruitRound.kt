package com.whoosh.fruit

import com.whoosh.game.Crowd
import com.whoosh.game.Hand
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.max
import kotlin.random.Random

class Flying(val id: Int, val kind: Kind, val slot: Int, var at: Vec2, var velocity: Vec2, val radius: Float) {
    var age = 0f
}

sealed interface Happening {
    data class Launched(val what: Flying) : Happening

    /** [way] is the direction of the swing. */
    data class Cut(val what: Flying, val way: Vec2, val slot: Int) : Happening

    data class Missed(val what: Flying) : Happening

    data class InkHit(val what: Flying, val slot: Int, val costsHeart: Boolean) : Happening

    data class Combo(val count: Int, val at: Vec2, val slot: Int) : Happening

    data class SuperHands(val slot: Int) : Happening

    data class GiantHit(val at: Vec2, val way: Vec2, val slot: Int, val left: Int) : Happening

    data object Finale : Happening

    data class Over(val stars: Int) : Happening
}

/** One round: what flies, what is cut, and how much colour has come back. No drawing, no sound. */
class FruitRound(level: Level, private val people: Int, private val random: Random, delayS: Float = 0f) {
    private val rules = Rules.of(level).forDelay(delayS)

    /**
     * What steady play without misses launches for one player; the colour of one fruit follows from it,
     * shared among the players [here] at the time, so that it does not matter how many come and go.
     */
    private val quota = Rules.WAVES_S / ((rules.everySlow + rules.everyFast) / 2)
    private var here = 1
    private var zones = emptyMap<Int, Pair<Float, Float>>()

    private val wait = FloatArray(people) { FIRST_S + it * 0.4f }
    private val recent = List(people) { ArrayDeque<Boolean>() }
    private val cuts = List(people) { ArrayDeque<Float>() }
    private val superUntil = FloatArray(people)
    private val events = mutableListOf<Happening>()
    private val inSwing = HashSet<Pair<Int, Side>>()
    private val tips = HashMap<Pair<Int, Side>, Vec2>()
    private var ids = 0
    private var fruitColour = 0f
    /** Hits the giant takes in all. */
    var giantAll = Rules.GIANT_HITS * people
        private set
    private var giantLeft = giantAll

    val flying = mutableListOf<Flying>()
    val score = IntArray(people)
    var time = 0f
        private set
    var hearts = rules.hearts
        private set
    var over = false
        private set

    val finale: Boolean get() = time >= Rules.WAVES_S
    val timeLeft: Float get() = max(0f, Rules.WAVES_S + Rules.FINALE_S - time)

    val colour: Float
        get() {
            val giantPart = 1f - giantLeft.toFloat() / giantAll
            return (fruitColour + Rules.GIANT_SHARE * giantPart).coerceIn(0f, 1f)
        }

    fun superHands(slot: Int) = time < superUntil[slot]

    /**
     * Moves the round on by [dt] seconds. [fresh] says whether [players] come from a new picture: a
     * swing must be tested once, not again for every drawn frame.
     */
    fun update(dt: Float, players: List<Player>, fresh: Boolean): List<Happening> {
        events.clear()
        if (over) return emptyList()
        val wasFinale = finale
        time += dt
        here = Crowd.present(players, people)
        zones = Crowd.zones(players, people, EDGE)
        if (finale && !wasFinale) startFinale(players)
        if (!finale) launch(dt, players)
        move(dt)
        if (fresh) swings(players)
        if (timeLeft <= 0f || giantLeft <= 0 || (rules.hearts > 0 && hearts <= 0)) finish()
        return events.toList()
    }

    private fun launch(dt: Float, players: List<Player>) {
        for (player in players) {
            val slot = player.slot
            if (slot >= people) continue
            wait[slot] -= dt
            if (wait[slot] > 0f || flying.count { it.slot == slot } >= rules.maxInAir) continue
            val progress = time / Rules.WAVES_S
            val every = rules.everySlow + (rules.everyFast - rules.everySlow) * progress
            wait[slot] = every * pace(slot)
            val made = throwUp(player, pick())
            flying += made
            events += Happening.Launched(made)
        }
    }

    /** Slower when a player misses a lot, faster when everything is hit. */
    private fun pace(slot: Int): Float {
        val seen = recent[slot]
        if (seen.size < RECENT / 2) return 1f
        val rate = seen.count { it }.toFloat() / seen.size
        return (1f + (rules.target - rate)).coerceIn(0.75f, 1.5f)
    }

    private fun pick(): Kind {
        val roll = random.nextFloat()
        val inkNow = flying.any { it.kind == Kind.INK }
        return when {
            !inkNow && roll < rules.inkChance -> Kind.INK
            roll > 1f - Rules.STAR_CHANCE -> Kind.STAR
            roll > 1f - Rules.STAR_CHANCE - Rules.BONUS_CHANCE -> Kind.POMEGRANATE
            else -> FRUIT[random.nextInt(FRUIT.size)]
        }
    }

    /** From below the picture up into the player's reach and down again. */
    private fun throwUp(player: Player, kind: Kind): Flying {
        val size = player.body.scale
        val middle = player.body.shoulders
        val side = if (random.nextBoolean()) 1f else -1f
        val (left, right) = zones[player.slot] ?: (EDGE to Stage.WIDTH - EDGE)
        val radius = size * radiusOf(kind)
        val x = (middle.x + side * size * (0.35f + random.nextFloat() * 1.15f))
            .coerceIn(left + radius, right - radius)
        val top = (middle.y + size * (0.2f - random.nextFloat() * 1.3f)).coerceIn(radius, 0.8f)
        val start = 1f + radius
        val flight = if (kind == Kind.INK) rules.flight else rules.fruitFlight
        val up = flight / 2
        val gravity = 2 * (start - top) / (up * up)
        val drift = (middle.x - x) * 0.25f * random.nextFloat() / flight
        return Flying(ids++, kind, player.slot, Vec2(x, start), Vec2(drift, -gravity * up), radius)
            .also { gravities[it.id] = gravity }
    }

    private val gravities = HashMap<Int, Float>()

    private fun move(dt: Float) {
        for (thing in flying.toList()) {
            thing.age += dt
            val g = gravities[thing.id] ?: 0f
            thing.at = thing.at + thing.velocity * dt + Vec2(0f, g * dt * dt / 2)
            thing.velocity = thing.velocity + Vec2(0f, g * dt)
            if (thing.at.y > 1f + thing.radius && thing.velocity.y > 0f) {
                remove(thing)
                if (thing.kind != Kind.INK) {
                    remember(thing.slot, hit = false)
                    events += Happening.Missed(thing)
                }
            }
        }
    }

    private fun swings(players: List<Player>) {
        // A hand that went out of sight has ended its swing.
        val here = players.flatMap { p -> p.hands.map { p.slot to it.side } }.toSet()
        inSwing.retainAll(here)
        tips.keys.retainAll(here)
        for (player in players) for (hand in player.hands) swing(player, hand)
    }

    private fun swing(player: Player, hand: Hand) {
        val scale = player.body.scale
        val key = player.slot to hand.side
        val tip = Blade.tip(player, hand, superHands(player.slot))
        val tipFrom = tips.put(key, tip) ?: (hand.from + (tip - hand.at))
        if (hand.velocity.length / scale < rules.slashSpeed) {
            inSwing.remove(key)
            return
        }
        val reach = scale * Rules.HAND * (if (superHands(player.slot)) Rules.SUPER_REACH else 1f)
        val way = hand.velocity * (1f / hand.velocity.length)
        for (thing in flying.toList()) {
            // Ink only meets the hand: the sword's longer reach would cost hearts.
            val hit = if (thing.kind == Kind.INK) apart(thing.at, hand.from, hand.at) <= thing.radius * rules.hitSize + reach
            else apart(thing.at, hand.from, hand.at) <= thing.radius * rules.fruitHit + reach ||
                bladeMeets(thing, hand, tipFrom, tip, thing.radius * rules.fruitHit + scale * Blade.THICK)
            if (!hit) continue
            if (thing.kind == Kind.GIANT) hitGiant(thing, hand, way, player.slot, key) else cut(thing, way, player.slot)
        }
        inSwing += key
    }

    /** Along the sword, point by point, each along its way since the last picture. */
    private fun bladeMeets(thing: Flying, hand: Hand, tipFrom: Vec2, tip: Vec2, near: Float) = (1..BLADE_POINTS).any {
        val t = it.toFloat() / BLADE_POINTS
        apart(thing.at, hand.from + (tipFrom - hand.from) * t, hand.at + (tip - hand.at) * t) <= near
    }

    private fun cut(thing: Flying, way: Vec2, slot: Int) {
        remove(thing)
        if (thing.kind == Kind.INK) {
            val costs = rules.hearts > 0
            if (costs) hearts--
            events += Happening.InkHit(thing, slot, costs)
            return
        }
        remember(thing.slot, hit = true)
        val worth = if (thing.kind == Kind.POMEGRANATE) 2 else 1
        score[slot] += worth
        // Slower fruit is worth more, or slowing down for a struggling child would cost them colour.
        fruitColour = (fruitColour + (1f - Rules.GIANT_SHARE) * worth * pace(thing.slot) / (quota * here))
            .coerceAtMost(1f - Rules.GIANT_SHARE)
        events += Happening.Cut(thing, way, slot)
        if (thing.kind == Kind.STAR) {
            superUntil[slot] = time + Rules.SUPER_S
            events += Happening.SuperHands(slot)
        }
        combo(slot, thing.at)
    }

    private fun combo(slot: Int, at: Vec2) {
        val mine = cuts[slot]
        mine.addLast(time)
        while (time - mine.first() > Rules.COMBO_S) mine.removeFirst()
        if (mine.size >= Rules.COMBO) {
            events += Happening.Combo(mine.size, at, slot)
            mine.clear()
        }
    }

    /** The giant counts whole swings, so that one long swing is one hit. */
    private fun hitGiant(giant: Flying, hand: Hand, way: Vec2, slot: Int, key: Pair<Int, Side>) {
        if (key in inSwing || giantLeft <= 0) return
        giantLeft--
        score[slot]++
        events += Happening.GiantHit(hand.at, way, slot, giantLeft)
    }

    /** Beside a single player, between two: never in front of a face. */
    private fun giantPlace(players: List<Player>): Vec2 {
        if (players.isEmpty()) return Vec2(Stage.WIDTH / 2, 0.45f)
        val xs = players.map { it.body.shoulders.x }
        val y = players.map { it.body.shoulders.y - it.body.scale * 0.3f }.average().toFloat()
        val x = if (players.size > 1) xs.average().toFloat() else {
            val right = xs[0] < Stage.WIDTH / 2
            xs[0] + players[0].body.scale * 1.6f * (if (right) 1 else -1)
        }
        return Vec2(
            x.coerceIn(GIANT_RADIUS, Stage.WIDTH - GIANT_RADIUS), y.coerceIn(GIANT_RADIUS + 0.12f, 0.7f),
        )
    }

    private fun startFinale(players: List<Player>) {
        // The giant takes as many hits as there are players to give them.
        giantAll = Rules.GIANT_HITS * here
        giantLeft = giantAll
        flying.clear()
        gravities.clear()
        flying += Flying(ids++, Kind.GIANT, 0, giantPlace(players), Vec2(0f, 0f), GIANT_RADIUS)
        events += Happening.Finale
    }

    private fun finish() {
        over = true
        val won = Rules.STARS.count { colour >= it }
        events += Happening.Over(max(won, rules.minStars))
    }

    private fun remember(slot: Int, hit: Boolean) {
        recent[slot].addLast(hit)
        if (recent[slot].size > RECENT) recent[slot].removeFirst()
    }

    private fun remove(thing: Flying) {
        flying -= thing
        gravities -= thing.id
    }

    private fun radiusOf(kind: Kind) = when (kind) {
        Kind.WATERMELON -> 0.48f
        Kind.LEMON, Kind.KIWI -> 0.30f
        else -> 0.36f
    }

    private companion object {
        const val FIRST_S = 1f
        const val RECENT = 12
        const val EDGE = 0.04f
        const val GIANT_RADIUS = 0.2f
        const val BLADE_POINTS = 4
        val FRUIT = listOf(Kind.APPLE, Kind.ORANGE, Kind.LEMON, Kind.KIWI, Kind.WATERMELON)

        /** How far [p] is from the line a to b: a fast hand crosses a fruit between two pictures. */
        fun apart(p: Vec2, a: Vec2, b: Vec2): Float {
            val way = b - a
            val long = way.x * way.x + way.y * way.y
            if (long < 1e-9f) return (p - a).length
            val t = (((p.x - a.x) * way.x + (p.y - a.y) * way.y) / long).coerceIn(0f, 1f)
            return (p - (a + way * t)).length
        }
    }
}
