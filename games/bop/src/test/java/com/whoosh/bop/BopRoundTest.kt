package com.whoosh.bop

import com.whoosh.game.Body
import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Point
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.min
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BopRoundTest {
    private val dt = 1f / 60
    private val size = 0.18f

    private fun middle(slot: Int, people: Int) = Stage.WIDTH * (slot + 0.5f) / people

    /** A player standing in the middle of their part; [head] moves the nose from where it would be. */
    private fun player(slot: Int, people: Int, vararg hands: Hand, head: Vec2 = Vec2(0f, 0f)): Player {
        val x = middle(slot, people)
        val points = MutableList(Joint.COUNT) { Point(Vec2(x, 0.5f), 1f) }
        points[Joint.LEFT_SHOULDER] = Point(Vec2(x - size / 2, 0.5f), 1f)
        points[Joint.RIGHT_SHOULDER] = Point(Vec2(x + size / 2, 0.5f), 1f)
        points[Joint.NOSE] = Point(Vec2(x, 0.5f - 0.8f * size) + head * size, 1f)
        return Player(
            slot, Body(points),
            hands.firstOrNull { it.side == Side.LEFT }, hands.firstOrNull { it.side == Side.RIGHT },
        )
    }

    /** A hand from [from] to [to] at [speed] shoulder widths a second. */
    private fun hand(from: Vec2, to: Vec2, speed: Float = 3f, side: Side = Side.LEFT): Hand {
        val way = (to - from).let { if (it.length > 0) it * (1 / it.length) else Vec2(1f, 0f) }
        return Hand(side, from, to, way * (speed * size))
    }

    /** A punch that ends on [at], coming from nearer the body. */
    private fun punchAt(at: Vec2, slot: Int, people: Int, speed: Float = 3f): Hand {
        val side = if (at.x < middle(slot, people)) Side.LEFT else Side.RIGHT
        val from = Vec2(middle(slot, people), 0.5f) + (at - Vec2(middle(slot, people), 0.5f)) * 0.8f
        return hand(from, at, speed, side)
    }

    /**
     * Plays a round in which each balloon is bopped with chance [skill] after [react] seconds, and each ball
     * is dodged with chance [dodge].
     */
    private fun play(
        level: Level,
        people: Int = 1,
        skill: Float = 1f,
        dodge: Float = 1f,
        react: Float = 0.5f,
        seed: Int = 1,
        delayS: Float = 0f,
        present: List<Int> = (0 until people).toList(),
    ): Pair<BopRound, List<Happening>> {
        val random = Random(seed)
        val round = BopRound(level, people, Random(seed), delayS)
        val all = mutableListOf<Happening>()
        val doomed = HashMap<Int, Boolean>()
        var tick = 0
        while (!round.over && tick < 6000) {
            val players = present.map { slot ->
                val ball = round.balls.firstOrNull { it.slot == slot && round.flying(it) }
                val away = doomed.getOrPut(-1 - (ball?.id ?: -1)) { random.nextFloat() < dodge }
                val head = when {
                    ball == null || !away -> Vec2(0f, 0f)
                    ball.from.x == ball.to.x -> Vec2(1.2f, 0f)
                    else -> Vec2(0f, 1.2f)
                }
                val giant = round.giant
                val aim = round.balloons.firstOrNull {
                    it.slot == slot && it.age > react && doomed.getOrPut(it.id) { random.nextFloat() < skill }
                }
                when {
                    giant != null && skill > 0f && tick % 12 < 6 -> player(slot, people, punchAt(giant.at, slot, people), head = head)
                    aim != null -> player(slot, people, punchAt(aim.at, slot, people), head = head)
                    else -> player(slot, people, head = head)
                }
            }
            all += round.update(dt, players, fresh = true)
            tick++
        }
        return round to all
    }

    private fun stars(events: List<Happening>) = events.filterIsInstance<Happening.Over>().single().stars

    @Test
    fun `a party of four with two there can still win three stars`() {
        val (round, events) = play(Level.KID, people = 4, present = listOf(0, 2))
        assertEquals(3, stars(events))
        assertTrue("${round.colour}", round.colour > 0.85f)
    }

    @Test
    fun `a child who only stands there still gets a star in Kid and cannot lose`() {
        val (round, events) = play(Level.KID, skill = 0f, dodge = 0f)
        assertEquals(1, stars(events))
        assertTrue(round.time >= Rules.WAVES_S + Rules.FINALE_S - 0.1f)
        assertTrue(events.any { it is Happening.Splotted && !it.costsHeart })
    }

    @Test
    fun `bopping everything and dodging everything gives three stars`() {
        for (level in Level.entries) for (people in 1..2) {
            val (round, events) = play(level, people)
            assertEquals("$level $people", 3, stars(events))
            assertEquals(round.giant?.radius, Giant.BIG)
            assertTrue(events.any { it is Happening.Dodged })
            assertTrue(events.none { it is Happening.Splotted })
        }
    }

    @Test
    fun `a hero who never dodges runs out of hearts`() {
        val (round, events) = play(Level.HERO, dodge = 0f)
        assertEquals(0, round.hearts)
        assertTrue(round.time < Rules.WAVES_S)
        assertEquals(3, events.count { it is Happening.Splotted && it.costsHeart })
    }

    @Test
    fun `a child who bops two thirds of the balloons gets two stars`() {
        val got = (1..10).map { stars(play(Level.KID, skill = 0.66f, dodge = 0.66f, seed = it).second) }
        assertTrue(got.toString(), got.all { it >= 2 })
    }

    @Test
    fun `balloons wait beside or above the body, within reach and never over the face`() {
        for (people in 1..2) {
            val round = BopRound(Level.HERO, people, Random(3))
            repeat(3000) {
                round.update(dt, (0 until people).map { player(it, people) }, fresh = true)
                for (b in round.balloons) {
                    val x = middle(b.slot, people)
                    val nose = Vec2(x, 0.5f - 0.8f * size)
                    assertTrue((b.at - nose).length > b.radius + Rules.HEAD * size)
                    val shoulder = Vec2(x + if (b.at.x < x) -size / 2 else size / 2, 0.5f)
                    val reach = (b.at - shoulder).length - b.radius * 1.1f - Rules.GLOVE * size
                    assertTrue("$reach", reach <= ARM * size)
                    assertTrue(b.at.y <= 0.5f + 0.1f * size)
                    val width = Stage.WIDTH / people
                    assertTrue(b.at.x > b.slot * width && b.at.x < (b.slot + 1) * width)
                }
                if (round.finale) return@repeat
            }
        }
    }

    @Test
    fun `a slow hand does not pop a balloon and a punch does`() {
        val round = BopRound(Level.HERO, 1, Random(2))
        var balloon: Balloon? = null
        while (balloon == null) {
            round.update(dt, listOf(player(0, 1)), fresh = true)
            balloon = round.balloons.firstOrNull()
        }
        val slow = round.update(dt, listOf(player(0, 1, punchAt(balloon.at, 0, 1, speed = 1f))), fresh = true)
        assertTrue(slow.none { it is Happening.Popped })
        val fast = round.update(dt, listOf(player(0, 1, punchAt(balloon.at, 0, 1))), fresh = true)
        assertTrue(fast.any { it is Happening.Popped && it.what == balloon })
    }

    @Test
    fun `a glove in the way blocks a ball without harm or colour`() {
        val round = BopRound(Level.HERO, 1, Random(4))
        var events = emptyList<Happening>()
        while (events.none { it is Happening.Blocked }) {
            val ball = round.balls.firstOrNull { round.flying(it) }
            val hands = if (ball == null) emptyArray() else arrayOf(hand(ball.at - Vec2(0.01f, 0f), ball.at, 0f))
            events = round.update(dt, listOf(player(0, 1, *hands)), fresh = true)
            assertTrue(round.time < 20f)
        }
        assertEquals(3, round.hearts)
        assertEquals(0f, round.colour, 0f)
    }

    @Test
    fun `balls come from the side or from above, and both can be dodged`() {
        val (_, events) = play(Level.HERO, seed = 7)
        val dodged = events.filterIsInstance<Happening.Dodged>().map { it.what }
        assertTrue(dodged.any { it.from.x == it.to.x })
        assertTrue(dodged.any { it.from.y == it.to.y })
    }

    @Test
    fun `the giant counts whole punches`() {
        val round = BopRound(Level.KID, 1, Random(1))
        while (!round.finale) round.update(0.1f, listOf(player(0, 1)), fresh = true)
        val giant = checkNotNull(round.giant)
        var hits = 0
        repeat(10) {
            val events = round.update(dt, listOf(player(0, 1, punchAt(giant.at, 0, 1))), fresh = true)
            hits += events.count { it is Happening.GiantHit }
        }
        assertEquals(1, hits)
        round.update(dt, listOf(player(0, 1)), fresh = true)
        val again = round.update(dt, listOf(player(0, 1, punchAt(giant.at, 0, 1))), fresh = true)
        assertEquals(1, again.count { it is Happening.GiantHit })
        assertTrue(giant.radius > Giant.SMALL)
    }

    @Test
    fun `the giant is beside a single player, not in front of the face`() {
        val round = BopRound(Level.KID, 1, Random(1))
        while (!round.finale) round.update(0.1f, listOf(player(0, 1)), fresh = true)
        val giant = checkNotNull(round.giant)
        val nose = Vec2(middle(0, 1), 0.5f - 0.8f * size)
        assertTrue((giant.at - nose).length > Giant.BIG + Rules.HEAD * size)
    }

    @Test
    fun `three quick pops make a combo`() {
        val (_, events) = play(Level.HERO, react = 0f)
        assertTrue(events.any { it is Happening.Combo })
    }

    @Test
    fun `a late TV gives balloons longer and slows the balls`() {
        val late = Rules.of(Level.KID).forDelay(0.42f)
        val phone = Rules.of(Level.KID).forDelay(0.12f)
        assertEquals(phone.life + 0.6f, late.life, 1e-4f)
        assertEquals(phone.dodgeFlight + 0.6f, late.dodgeFlight, 1e-4f)
        assertEquals(Rules.of(Level.KID), Rules.of(Level.KID).forDelay(0f))
        val (_, events) = play(Level.HERO, react = 2f, delayS = 0.42f)
        assertTrue(events.any { it is Happening.Popped })
    }

    @Test
    fun `missing a lot slows the balloons down`() {
        val all = play(Level.HERO, skill = 1f).second.count { it is Happening.Appeared }
        val few = play(Level.HERO, skill = 0.2f).second.count { it is Happening.Appeared }
        assertTrue("$few vs $all", few < all)
        assertFalse(few == 0)
    }

    @Test
    fun `colour never runs past full`() {
        val (round, _) = play(Level.KID, people = 2)
        assertTrue(min(round.colour, 1f) == round.colour)
    }

    private companion object {
        /** A child's arm from the shoulder, in shoulder widths. */
        const val ARM = 1.45f
    }
}
