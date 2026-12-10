package com.whoosh.bop

import com.whoosh.game.Crowd
import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.max
import kotlin.random.Random

/** One of Blot's balloons, waiting beside a player. [paint] picks its colour. */
class Balloon(val id: Int, val slot: Int, val spot: Spot, val at: Vec2, val radius: Float, val paint: Int) {
    var age = 0f
}

/** A soft ink ball. It shakes at [from] for a while, then flies to [to]. */
class Ball(val id: Int, val slot: Int, val from: Vec2, val to: Vec2, val radius: Float) {
    var age = 0f
    var at = from
}

/** The finale's balloon; it grows with every bop until it pops. */
class Giant(val at: Vec2) {
    var radius = Giant.SMALL

    companion object {
        const val SMALL = 0.17f
        const val BIG = 0.25f
    }
}

sealed interface Happening {
    data class Appeared(val what: Balloon) : Happening

    /** [way] is the direction of the punch. */
    data class Popped(val what: Balloon, val way: Vec2, val slot: Int) : Happening

    data class FloatedAway(val what: Balloon) : Happening

    data class Coming(val what: Ball) : Happening

    data class Dodged(val what: Ball) : Happening

    data class Blocked(val what: Ball, val way: Vec2) : Happening

    data class Splotted(val what: Ball, val costsHeart: Boolean) : Happening

    data class Combo(val count: Int, val at: Vec2, val slot: Int) : Happening

    data class GiantHit(val at: Vec2, val way: Vec2, val slot: Int, val left: Int) : Happening

    data object Finale : Happening

    data class Over(val stars: Int) : Happening
}

/** One round: which balloons wait, which are popped, which balls come, and how much colour is back. */
class BopRound(level: Level, private val people: Int, private val random: Random, delayS: Float = 0f) {
    private val rules = Rules.of(level).forDelay(delayS)
    private val meanGroup = if (rules.most >= 3) MEAN_HERO else MEAN_KID

    /**
     * What steady play without misses brings one player; the colour of one balloon follows from it,
     * shared among the players [here] at the time, so that it does not matter how many come and go.
     */
    private val quota = Rules.WAVES_S / ((rules.everySlow + rules.everyFast) / 2) * meanGroup
    private val dodgeQuota = (Rules.WAVES_S - FIRST_BALL_S) / rules.dodgeEvery
    private var here = 1
    private var zones = emptyMap<Int, Pair<Float, Float>>()

    private val wait = FloatArray(people) { FIRST_S + it * 0.4f }
    private val ballWait = FloatArray(people) { FIRST_BALL_S + it * 2f }
    private val recent = List(people) { ArrayDeque<Boolean>() }
    private val pops = List(people) { ArrayDeque<Float>() }
    private val events = mutableListOf<Happening>()
    private val inSwing = HashSet<Pair<Int, Side>>()
    private var ids = 0
    private var won = 0f
    /** Hits the giant takes in all. */
    var giantAll = Rules.GIANT_HITS * people
        private set
    private var giantLeft = giantAll

    val balloons = mutableListOf<Balloon>()
    val balls = mutableListOf<Ball>()
    var giant: Giant? = null
        private set
    val score = IntArray(people)
    var time = 0f
        private set
    var hearts = rules.hearts
        private set
    var over = false
        private set

    val finale: Boolean get() = time >= Rules.WAVES_S
    val timeLeft: Float get() = max(0f, Rules.WAVES_S + Rules.FINALE_S - time)

    fun flying(ball: Ball) = ball.age >= rules.warn

    val colour: Float
        get() {
            val giantPart = 1f - giantLeft.toFloat() / giantAll
            return (won + Rules.GIANT_SHARE * giantPart).coerceIn(0f, 1f)
        }

    /** [fresh] says whether [players] come from a new picture: a punch is tested once, not every frame. */
    fun update(dt: Float, players: List<Player>, fresh: Boolean): List<Happening> {
        events.clear()
        if (over) return emptyList()
        val wasFinale = finale
        time += dt
        here = Crowd.present(players, people)
        zones = Crowd.zones(players, people, EDGE)
        if (finale && !wasFinale) startFinale(players)
        if (!finale) {
            spawn(dt, players)
            throwBalls(dt, players)
        }
        age(dt)
        moveBalls(dt, players)
        if (fresh) punches(players)
        if (timeLeft <= 0f || giantLeft <= 0 || (rules.hearts > 0 && hearts <= 0)) finish()
        return events.toList()
    }

    private fun spawn(dt: Float, players: List<Player>) {
        for (player in players) {
            val slot = player.slot
            if (slot >= people) continue
            wait[slot] -= dt
            if (wait[slot] > 0f) continue
            val made = group(player)
            if (made.isEmpty()) continue
            val every = rules.everySlow + (rules.everyFast - rules.everySlow) * time / Rules.WAVES_S
            wait[slot] = every * pace(slot) * made.size / meanGroup
            balloons += made
            made.forEach { events += Happening.Appeared(it) }
        }
    }

    /** One balloon, or a pair for a one-two, or three; only where there is room. */
    private fun group(player: Player): List<Balloon> {
        val roll = random.nextFloat()
        val size = when {
            rules.most >= 3 && roll < 0.2f -> 3
            roll < (if (rules.most >= 3) 0.6f else 0.3f) -> 2
            else -> 1
        }
        val shapes = when (size) {
            3 -> listOf(listOf(Spot.SIDE_LEFT, Spot.TOP, Spot.SIDE_RIGHT), listOf(Spot.UP_LEFT, Spot.TOP, Spot.UP_RIGHT))
            2 -> listOf(listOf(Spot.SIDE_LEFT, Spot.SIDE_RIGHT), listOf(Spot.UP_LEFT, Spot.UP_RIGHT))
            else -> Spot.entries.map { listOf(it) }
        }
        val taken = balloons.filter { it.slot == player.slot }.map { it.spot }.toSet()
        val fits = shapes.filter { shape -> shape.none { it in taken } && shape.all { place(player, it) != null } }
        if (fits.isEmpty()) return if (size > 1) groupOfOne(player, taken) else emptyList()
        return fits[random.nextInt(fits.size)].map { balloon(player, it) }
    }

    private fun groupOfOne(player: Player, taken: Set<Spot>): List<Balloon> {
        val free = Spot.entries.filter { it !in taken && place(player, it) != null }
        return if (free.isEmpty()) emptyList() else listOf(balloon(player, free[random.nextInt(free.size)]))
    }

    private fun balloon(player: Player, spot: Spot) =
        Balloon(ids++, player.slot, spot, checkNotNull(place(player, spot)), radius(player), random.nextInt(PAINTS))

    private fun radius(player: Player) = player.body.scale * Rules.BALLOON

    /** Where a balloon at [spot] goes: inside the player's part of the picture and never over the face. */
    private fun place(player: Player, spot: Spot): Vec2? {
        val body = player.body
        val r = radius(player)
        val at = body.shoulders + Vec2(spot.x, spot.y) * body.scale
        val inside = Vec2(Crowd.fit(at.x, zone(player.slot), r), at.y.coerceIn(TOP + r, BOTTOM - r))
        val head = body[Joint.NOSE].at
        if ((inside - head).length < r + Rules.HEAD * body.scale * 1.3f) return null
        if (balloons.any { it.slot != player.slot && (it.at - inside).length < it.radius + r }) return null
        return inside
    }

    /** Slower when a player misses a lot, faster when everything is bopped. */
    private fun pace(slot: Int): Float {
        val seen = recent[slot]
        if (seen.size < RECENT / 2) return 1f
        val rate = seen.count { it }.toFloat() / seen.size
        return (1f + (rules.target - rate)).coerceIn(0.75f, 1.5f)
    }

    /** The player's part of the picture, around where they stand now. */
    private fun zone(slot: Int): Pair<Float, Float> = zones[slot] ?: (EDGE to Stage.WIDTH - EDGE)

    private fun age(dt: Float) {
        for (balloon in balloons.toList()) {
            balloon.age += dt
            if (balloon.age < rules.life) continue
            balloons -= balloon
            remember(balloon.slot, hit = false)
            events += Happening.FloatedAway(balloon)
        }
    }

    private fun throwBalls(dt: Float, players: List<Player>) {
        for (player in players) {
            val slot = player.slot
            if (slot >= people) continue
            ballWait[slot] -= dt
            if (ballWait[slot] > 0f || balls.any { it.slot == slot }) continue
            ballWait[slot] = rules.dodgeEvery
            val ball = ball(player) ?: continue
            balls += ball
            events += Happening.Coming(ball)
        }
    }

    /**
     * From the side at head height, to duck under; or from above, to lean away from. Null when there is
     * room for neither, as beside a neighbour in a crowded party.
     */
    private fun ball(player: Player): Ball? {
        val scale = player.body.scale
        val head = player.body[Joint.NOSE].at
        val r = scale * Rules.BALL
        val zone = zone(player.slot)
        // A ball may start under the score: it is only there for a moment.
        val above = Vec2(head.x, (head.y - 2.2f * scale).coerceAtLeast(BALL_TOP + r))
        val roomAbove = head.y - above.y >= r + Rules.HEAD * scale + 0.2f * scale
        val roomAside = zone.second - zone.first >= 2 * r + ASIDE * scale
        if (roomAbove && (random.nextBoolean() || !roomAside)) {
            return Ball(ids++, player.slot, above, Vec2(head.x, head.y + 2f * scale), r)
        }
        if (!roomAside) return null
        val side = if (random.nextBoolean()) 1f else -1f
        val from = Vec2(Crowd.fit(head.x + side * 2.2f * scale, zone, r), head.y)
        val to = Vec2(Crowd.fit(head.x - side * 2.4f * scale, zone, r), head.y)
        return Ball(ids++, player.slot, from, to, r)
    }

    private fun moveBalls(dt: Float, players: List<Player>) {
        for (ball in balls.toList()) {
            ball.age += dt
            if (!flying(ball)) continue
            val t = (ball.age - rules.warn) / rules.dodgeFlight
            ball.at = ball.from + (ball.to - ball.from) * t.coerceAtMost(1f)
            val player = players.firstOrNull { it.slot == ball.slot }
            if (player != null && blocked(ball, player)) continue
            if (player != null && (ball.at - player.body[Joint.NOSE].at).length < ball.radius + Rules.HEAD * player.body.scale) {
                balls -= ball
                val costs = rules.hearts > 0
                if (costs) hearts--
                events += Happening.Splotted(ball, costs)
            } else if (t >= 1f) {
                balls -= ball
                won = (won + Rules.DODGE_SHARE / (dodgeQuota * here)).coerceAtMost(SHARES)
                score[ball.slot]++
                events += Happening.Dodged(ball)
            }
        }
    }

    /** A glove in the way sends the ball back; no colour, no harm. */
    private fun blocked(ball: Ball, player: Player): Boolean {
        val reach = ball.radius + Rules.GLOVE * player.body.scale
        val hand = player.hands.firstOrNull { apart(ball.at, it.from, it.at) <= reach } ?: return false
        balls -= ball
        val away = ball.at - hand.at
        events += Happening.Blocked(ball, if (away.length > 1e-4f) away * (1f / away.length) else Vec2(0f, -1f))
        return true
    }

    private fun punches(players: List<Player>) {
        // A hand that went out of sight has ended its punch.
        val here = players.flatMap { p -> p.hands.map { p.slot to it.side } }.toSet()
        inSwing.retainAll(here)
        for (player in players) for (hand in player.hands) punch(player, hand)
    }

    private fun punch(player: Player, hand: Hand) {
        val scale = player.body.scale
        val key = player.slot to hand.side
        if (hand.velocity.length / scale < rules.punchSpeed) {
            inSwing.remove(key)
            return
        }
        val reach = scale * Rules.GLOVE
        val way = hand.velocity * (1f / hand.velocity.length)
        for (balloon in balloons.toList()) {
            if (apart(balloon.at, hand.from, hand.at) > balloon.radius * rules.hitSize + reach) continue
            pop(balloon, way, player.slot)
        }
        giant?.let { if (apart(it.at, hand.from, hand.at) <= it.radius + reach) hitGiant(it, way, player.slot, key) }
        inSwing += key
    }

    private fun pop(balloon: Balloon, way: Vec2, slot: Int) {
        balloons -= balloon
        remember(balloon.slot, hit = true)
        score[slot]++
        // Slower balloons are worth more, or slowing down for a struggling child would cost them colour.
        won = (won + (SHARES - Rules.DODGE_SHARE) * pace(balloon.slot) / (quota * here)).coerceAtMost(SHARES)
        events += Happening.Popped(balloon, way, slot)
        combo(slot, balloon.at)
    }

    private fun combo(slot: Int, at: Vec2) {
        val mine = pops[slot]
        mine.addLast(time)
        while (time - mine.first() > Rules.COMBO_S) mine.removeFirst()
        if (mine.size >= Rules.COMBO) {
            events += Happening.Combo(mine.size, at, slot)
            mine.clear()
        }
    }

    /** The giant counts whole punches, so that one long punch is one bop. */
    private fun hitGiant(giant: Giant, way: Vec2, slot: Int, key: Pair<Int, Side>) {
        if (key in inSwing || giantLeft <= 0) return
        giantLeft--
        score[slot]++
        giant.radius = Giant.SMALL + (Giant.BIG - Giant.SMALL) * (giantAll - giantLeft) / giantAll
        events += Happening.GiantHit(giant.at - way * giant.radius, way, slot, giantLeft)
    }

    /** Above and beside a single player, between two: never in front of a face. */
    private fun giantPlace(players: List<Player>): Vec2 {
        if (players.isEmpty()) return Vec2(Stage.WIDTH / 2, 0.4f)
        val xs = players.map { it.body.shoulders.x }
        val y = players.map { it.body.shoulders.y - it.body.scale * 0.6f }.average().toFloat()
        val x = if (players.size > 1) xs.average().toFloat() else {
            val right = xs[0] < Stage.WIDTH / 2
            xs[0] + players[0].body.scale * 2f * (if (right) 1 else -1)
        }
        return Vec2(
            x.coerceIn(Giant.BIG, Stage.WIDTH - Giant.BIG), y.coerceIn(Giant.BIG + TOP, BOTTOM - Giant.BIG),
        )
    }

    private fun startFinale(players: List<Player>) {
        // The giant takes as many hits as there are players to give them.
        giantAll = Rules.GIANT_HITS * here
        giantLeft = giantAll
        balloons.clear()
        balls.clear()
        giant = Giant(giantPlace(players))
        events += Happening.Finale
    }

    private fun finish() {
        over = true
        val stars = Rules.STARS.count { colour >= it }
        events += Happening.Over(max(stars, rules.minStars))
    }

    private fun remember(slot: Int, hit: Boolean) {
        recent[slot].addLast(hit)
        if (recent[slot].size > RECENT) recent[slot].removeFirst()
    }

    private companion object {
        const val FIRST_S = 1f
        const val FIRST_BALL_S = 7f
        const val RECENT = 12
        const val EDGE = 0.04f

        /** Shoulder widths a ball from the side needs, besides itself, to fly past a head. */
        const val ASIDE = 3f

        /** Under the score and above the floor. */
        const val TOP = 0.14f
        const val BOTTOM = 0.95f
        const val BALL_TOP = 0.08f
        const val PAINTS = 6
        const val MEAN_KID = 1.3f
        const val MEAN_HERO = 1.8f
        const val SHARES = 1f - Rules.GIANT_SHARE

        /** How far [p] is from the line a to b: a fast hand crosses a balloon between two pictures. */
        fun apart(p: Vec2, a: Vec2, b: Vec2): Float {
            val way = b - a
            val long = way.x * way.x + way.y * way.y
            if (long < 1e-9f) return (p - a).length
            val t = (((p.x - a.x) * way.x + (p.y - a.y) * way.y) / long).coerceIn(0f, 1f)
            return (p - (a + way * t)).length
        }
    }
}
