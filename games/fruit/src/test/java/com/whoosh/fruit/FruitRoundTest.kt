package com.whoosh.fruit

import com.whoosh.game.Body
import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Point
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FruitRoundTest {
    private val dt = 1f / 60
    private val size = 0.18f

    private fun player(slot: Int, people: Int, vararg hands: Hand): Player {
        val x = Stage.WIDTH * (slot + 0.5f) / people
        val points = MutableList(Joint.COUNT) { Point(Vec2(x, 0.5f), 1f) }
        points[Joint.LEFT_SHOULDER] = Point(Vec2(x - size / 2, 0.5f), 1f)
        points[Joint.RIGHT_SHOULDER] = Point(Vec2(x + size / 2, 0.5f), 1f)
        return Player(
            slot, Body(points),
            hands.firstOrNull { it.side == Side.LEFT }, hands.firstOrNull { it.side == Side.RIGHT },
        )
    }

    private fun hand(from: Vec2, to: Vec2, speed: Float = 2f, side: Side = Side.LEFT): Hand {
        val way = (to - from).let { if (it.length > 0) it * (1 / it.length) else Vec2(1f, 0f) }
        return Hand(side, from, to, way * (speed * size * 2))
    }

    private fun across(at: Vec2, side: Side = Side.LEFT) =
        hand(at - Vec2(0.1f, 0f), at + Vec2(0.1f, 0f), side = side)

    /** Plays a round in which each fruit is hit with chance [skill]; ink is left alone unless told. */
    private fun play(
        level: Level,
        people: Int = 1,
        skill: Float = 1f,
        hitInk: Boolean = false,
        seed: Int = 1,
    ): Pair<FruitRound, List<Happening>> {
        val random = Random(seed)
        val round = FruitRound(level, people, Random(seed))
        val all = mutableListOf<Happening>()
        val doomed = HashMap<Int, Boolean>()
        var tick = 0
        while (!round.over && tick < 6000) {
            val players = (0 until people).map { slot ->
                val aim = round.flying.firstOrNull { thing ->
                    thing.kind == Kind.GIANT && tick % 12 < 6 ||
                        thing.kind != Kind.GIANT && thing.slot == slot && thing.age > 0.8f &&
                        (thing.kind != Kind.INK || hitInk) &&
                        doomed.getOrPut(thing.id) { random.nextFloat() < skill }
                }
                if (aim == null) player(slot, people) else player(slot, people, across(aim.at))
            }
            all += round.update(dt, players, fresh = true)
            tick++
        }
        assertTrue("round ends", round.over)
        return round to all
    }

    private fun stars(all: List<Happening>) = all.filterIsInstance<Happening.Over>().single().stars

    @Test
    fun everythingFliesWithinReachAndInsideTheOwnZone() {
        for (people in 1..2) {
            val round = FruitRound(Level.KID, people, Random(2))
            val tops = HashMap<Int, Float>()
            repeat(60 * 55) {
                round.update(dt, List(people) { player(it, people) }, fresh = false)
                for (thing in round.flying) {
                    tops.merge(thing.id, thing.at.y) { a, b -> minOf(a, b) }
                    val home = Stage.WIDTH * (thing.slot + 0.5f) / people
                    assertTrue("sideways", abs(thing.at.x - home) < size * 1.8f)
                    assertTrue("zone", thing.at.x in thing.slot * Stage.WIDTH / people..(thing.slot + 1) * Stage.WIDTH / people)
                }
            }
            assertTrue(tops.size > 30)
            val finished = tops.values.toList().dropLast(4 * people)
            assertTrue("height", finished.all { it > 0.5f - size * 1.5f && it < 0.5f + size * 0.6f })
        }
    }

    @Test
    fun perfectPlayBringsAllColourBackAndThreeStars() {
        val (round, all) = play(Level.KID)
        assertTrue("colour ${round.colour}", round.colour > 0.85f)
        assertEquals(3, stars(all))
    }

    @Test
    fun aChildWhoHitsTwoThirdsGetsTwoStarsAndOneWhoHitsNothingGetsOne() {
        val few = (1..5).map { stars(play(Level.KID, skill = 0.66f, seed = it).second) }
        assertTrue("$few", few.all { it >= 2 })
        val round = FruitRound(Level.KID, 1, Random(1))
        var end: Happening.Over? = null
        repeat(60 * 80) {
            round.update(dt, listOf(player(0, 1)), true).filterIsInstance<Happening.Over>().forEach { end = it }
        }
        assertEquals(1, end!!.stars)
    }

    @Test
    fun kidLevelNeverEndsEarlyOverInkButHeroDoes() {
        val (kid, kidAll) = play(Level.KID, hitInk = true)
        assertTrue(kidAll.any { it is Happening.InkHit && !it.costsHeart })
        assertTrue(kid.time > Rules.WAVES_S)
        val (hero, _) = play(Level.HERO, hitInk = true)
        assertEquals(0, hero.hearts)
        assertTrue(hero.time < Rules.WAVES_S)
    }

    @Test
    fun aSlowHandOrARestingHandCutsNothing() {
        val round = FruitRound(Level.KID, 1, Random(1))
        repeat(60 * 20) {
            val aim = round.flying.firstOrNull()?.at ?: Vec2(0.5f, 0.5f)
            val slow = hand(aim - Vec2(0.01f, 0f), aim, speed = 0.4f)
            assertFalse(round.update(dt, listOf(player(0, 1, slow)), true).any { it is Happening.Cut })
        }
    }

    @Test
    fun aHandThatJumpsOverAFruitBetweenTwoPicturesCutsIt() {
        val round = FruitRound(Level.KID, 1, Random(4))
        while (round.flying.none { it.kind != Kind.INK && it.age > 0.6f }) round.update(dt, listOf(player(0, 1)), false)
        val at = round.flying.first { it.kind != Kind.INK }.at
        val jump = hand(at - Vec2(0.3f, 0.02f), at + Vec2(0.3f, -0.02f))
        assertTrue(round.update(dt, listOf(player(0, 1, jump)), true).any { it is Happening.Cut })
    }

    @Test
    fun theSamePictureIsNotTestedTwice() {
        val round = FruitRound(Level.KID, 1, Random(4))
        while (round.flying.isEmpty()) round.update(dt, listOf(player(0, 1)), false)
        val swing = player(0, 1, across(round.flying.first().at))
        assertFalse(round.update(dt, listOf(swing), fresh = false).any { it is Happening.Cut })
    }

    @Test
    fun aMissingPlayerGetsNoFruitAndTheOtherPlaysOn() {
        val round = FruitRound(Level.KID, 2, Random(1))
        val launched = (1..60 * 20).flatMap { round.update(dt, listOf(player(1, 2)), false) }
            .filterIsInstance<Happening.Launched>()
        assertTrue(launched.isNotEmpty() && launched.all { it.what.slot == 1 })
    }

    @Test
    fun missingALotSlowsTheFruitDown() {
        fun launched(skill: Float) = play(Level.KID, skill = skill, seed = 9).second
            .count { it is Happening.Launched }
        assertTrue(launched(0.1f) < launched(0.95f) * 0.8f)
    }

    @Test
    fun theGiantCountsSwingsNotPictures() {
        val round = FruitRound(Level.KID, 1, Random(1))
        while (!round.finale) round.update(dt, listOf(player(0, 1)), false)
        val giant = round.flying.single()
        val hits = (1..10).flatMap { round.update(dt, listOf(player(0, 1, across(giant.at))), true) }
            .filterIsInstance<Happening.GiantHit>()
        assertEquals(1, hits.size)
    }

    @Test
    fun bothPlayersTogetherFinishTheGiant() {
        val (round, all) = play(Level.KID, people = 2)
        assertEquals(0, all.filterIsInstance<Happening.GiantHit>().last().left)
        assertTrue(round.score.all { it > 0 })
    }

    @Test
    fun theGiantIsWithinReachAndNotInFrontOfAFace() {
        for (people in 1..2) {
            val round = FruitRound(Level.KID, people, Random(1))
            val players = List(people) { player(it, people) }
            while (!round.finale) round.update(dt, players, false)
            val giant = round.flying.single()
            for (p in players) {
                val face = p.body.shoulders - Vec2(0f, p.body.scale * 0.8f)
                assertTrue("face", (giant.at - face).length > giant.radius + p.body.scale * 0.3f)
                val near = (giant.at - p.body.shoulders).length - giant.radius * 1.35f
                assertTrue("reach $near", near < p.body.scale * 1.6f)
            }
        }
    }
}
