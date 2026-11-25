package com.whoosh.beat

import com.whoosh.audio.BeatMap
import com.whoosh.game.Body
import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Point
import com.whoosh.game.Side
import com.whoosh.game.Vec2
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BeatGameTest {
    private val size = 0.18f

    private fun map(period: Float, seconds: Float, loudFrom: Float = -1f): BeatMap {
        val beats = generateSequence(0.4f) { it + period }.takeWhile { it < seconds }.toList().toFloatArray()
        return BeatMap(beats, FloatArray(beats.size) { if (loudFrom >= 0 && beats[it] in loudFrom..loudFrom + 90f) 0.4f else 0.2f })
    }

    private fun player(slot: Int, left: Vec2?, right: Vec2?, x: Float = 0.5f + slot * 0.8f, y: Float = 0.5f): Player {
        val points = MutableList(Joint.COUNT) { Point(Vec2(x, y), 1f) }
        points[Joint.LEFT_SHOULDER] = Point(Vec2(x - size / 2, y), 1f)
        points[Joint.RIGHT_SHOULDER] = Point(Vec2(x + size / 2, y), 1f)
        fun hand(side: Side, at: Vec2?) = at?.let { Hand(side, it, it, Vec2(0f, 0f)) }
        return Player(slot, Body(points), hand(Side.LEFT, left), hand(Side.RIGHT, right))
    }

    private fun rest(slot: Int) = Vec2(0.5f + slot * 0.8f, 0.5f + size * 0.3f)

    /** Plays along: each hand goes to its next pad [early] seconds before the beat, [late] or not. */
    private fun play(
        round: BeatRound, people: Int, late: Float = 0f, early: Float = 0.05f, skill: Float = 1f, seed: Int = 3,
    ): List<BeatEvent> {
        val random = Random(seed)
        val will = round.notes.associate { it.id to (random.nextFloat() < skill) }
        val all = mutableListOf<BeatEvent>()
        var t = 0f
        while (!round.over && t < 400f) {
            val players = (0 until people).map { slot ->
                fun at(side: Side): Vec2 {
                    val note = round.notes.firstOrNull {
                        it.slot == slot && it.side == side && will.getValue(it.id) &&
                            t >= it.time + late - early && t < it.time + late + 0.08f
                    } ?: return rest(slot)
                    return round.target(note, List(people) { player(it, null, null) })!!.at
                }
                player(slot, at(Side.LEFT), at(Side.RIGHT))
            }
            all += round.update(t, players)
            t += 1f / 40
        }
        return all
    }

    private fun round(level: Level, people: Int = 1, period: Float = 0.5f, seed: Int = 1): BeatRound {
        val map = map(period, 80f)
        val part = Patterns.part(map, level)
        return BeatRound(Patterns.notes(map, part, level, people, Random(seed)), part.to, level, people)
    }

    private fun stars(events: List<BeatEvent>) = events.filterIsInstance<BeatEvent.Over>().single().stars

    @Test
    fun notesFallOnTheGridAndLeaveTimeToMove() {
        for (level in Level.entries) for (period in listOf(0.35f, 0.46f, 0.5f, 0.6f, 0.75f)) {
            val map = map(period, 100f)
            val notes = Patterns.notes(map, Patterns.part(map, level), level, 1, Random(2))
            val times = notes.map { it.time }.distinct().sorted()
            val grid = map.beats.toList() + map.beats.toList().zipWithNext { a, b -> (a + b) / 2 }
            assertTrue(times.all { t -> grid.any { kotlin.math.abs(it - t) < 1e-3 } })
            val closest = times.zipWithNext { a, b -> b - a }.min()
            assertTrue("$level $period: $closest", closest >= if (level == Level.KID) 0.75f else 0.35f)
            assertTrue("enough to do", times.size > 40)
            assertTrue(times.first() >= Patterns.LEAD_IN)
        }
    }

    @Test
    fun kidNeverCrossesArmsAndNoHandRepeatsASpot() {
        val map = map(0.5f, 100f)
        val notes = Patterns.notes(map, Patterns.part(map, Level.KID), Level.KID, 1, Random(5))
        assertTrue(notes.all { it.spot.side == it.side })
        for (side in Side.entries) {
            val mine = notes.filter { it.side == side && !it.boom }
            assertTrue(mine.zipWithNext().count { (a, b) -> a.spot == b.spot } < mine.size / 8)
        }
        val hero = Patterns.notes(map, Patterns.part(map, Level.HERO), Level.HERO, 1, Random(5))
        assertTrue(hero.any { it.spot.side != it.side })
    }

    @Test
    fun twoPlayersAnswerEachOtherAndBoomTogether() {
        val notes = round(Level.KID, people = 2).notes
        val solo = notes.groupBy { it.time }.values.filter { group -> group.map { it.slot }.distinct().size == 1 }
        assertTrue(solo.isNotEmpty() && solo.flatten().map { it.slot }.distinct().size == 2)
        val booms = notes.filter { it.boom }.groupBy { it.time }.values
        assertTrue(booms.isNotEmpty())
        assertTrue(booms.all { b -> b.size == 4 && b.map { it.slot }.distinct().size == 2 })
    }

    private fun shared(round: BeatRound) = round.notes.filter { it.shared }

    @Test
    fun bothHitTheSharedDrumAfterEachHadATurn() {
        for (level in Level.entries) {
            val drums = shared(round(level, people = 2)).groupBy { it.time }
            assertTrue("$level ${drums.size}", drums.size >= 2)
            assertTrue(drums.values.all { d -> d.map { it.slot }.toSet() == setOf(0, 1) })
            assertTrue(shared(round(level, people = 1)).isEmpty())
        }
    }

    @Test
    fun theSharedDrumIsInReachOfBothAndAwayFromThePauseButton() {
        val round = round(Level.KID, people = 2)
        for (gap in listOf(0.3f, 0.5f, 0.8f, 1.0f)) for (y in listOf(0.3f, 0.5f, 0.8f)) {
            fun at(slot: Int) = player(slot, null, null, 0.889f + (slot - 0.5f) * gap, y)
            val players = listOf(at(0), at(1))
            val drum = round.target(shared(round).first(), players)!!
            for (p in players) {
                val level = kotlin.math.abs(p.body.shoulders.x - drum.at.x) - drum.reach
                assertTrue("gap $gap: $level", level <= 1.2f * size)
            }
            assertTrue("gap $gap y $y: $drum", drum.at.y + drum.reach <= 0.85f)
        }
    }

    @Test
    fun eitherHandHitsTheSharedDrum() {
        for (level in Level.entries) {
            val round = round(level, people = 2)
            val note = shared(round).first()
            val bare = List(2) { player(it, null, null) }
            val at = round.target(note, bare)!!.at
            val away = round.update(note.time - 0.05f, listOf(player(0, rest(0), rest(0)), player(1, rest(1), rest(1))))
            assertTrue(away.none { it is BeatEvent.Hit && it.note.shared })
            val events = round.update(note.time, listOf(player(0, at, rest(0)), player(1, rest(1), at)))
            assertEquals(2, events.count { it is BeatEvent.Hit && it.note.shared })
        }
    }

    @Test
    fun whoIsAloneHitsTheSharedDrumBesideThem() {
        val round = round(Level.KID, people = 2)
        val note = shared(round).first { it.slot == 1 }
        val at = BeatRound.place(player(1, null, null), note.spot)
        val events = round.update(note.time, listOf(player(1, at, null)))
        assertTrue(events.any { it is BeatEvent.Hit && it.note.shared })
    }

    @Test
    fun playingAlongWinsThreeStars() {
        for (level in Level.entries) for (people in 1..2) {
            val round = round(level, people)
            assertEquals("$level $people", 3, stars(play(round, people)))
            assertTrue("${round.colour}", round.colour > 0.97f)
        }
    }

    @Test
    fun aChildTwoTenthsLateStillHitsOnKidButNotOnHero() {
        val kid = round(Level.KID)
        play(kid, 1, late = 0.2f)
        assertTrue(kid.colour > 0.95f)
        val hero = round(Level.HERO)
        play(hero, 1, late = 0.22f)
        assertTrue("${hero.colour}", hero.colour < 0.2f)
    }

    @Test
    fun goingToThePadEarlyCountsOnKid() {
        val kid = round(Level.KID)
        val events = play(kid, 1, early = 0.5f)
        assertTrue(kid.colour > 0.95f)
        assertTrue(events.filterIsInstance<BeatEvent.Hit>().all { it.note.time <= 400f })
    }

    @Test
    fun theWrongHandDoesNotCount() {
        val round = round(Level.KID)
        var t = 0f
        while (!round.over) {
            val note = round.pending.firstOrNull()
            val at = note?.let { BeatRound.place(player(0, null, null), it.spot) }
            round.update(t, listOf(player(0, at.takeIf { note?.side == Side.RIGHT }, at.takeIf { note?.side == Side.LEFT })))
            t += 1f / 40
        }
        assertEquals(0f, round.colour, 0.02f)
    }

    @Test
    fun kidAlwaysGetsAStarAndHeroRunsOutOfHearts() {
        assertEquals(1, stars(play(round(Level.KID), 1, skill = 0f)))
        val hero = round(Level.HERO)
        val events = play(hero, 1, skill = 0f)
        assertEquals(0, stars(events))
        assertEquals(3, events.count { it is BeatEvent.LostHeart })
        assertTrue(hero.pending.isNotEmpty())
    }

    @Test
    fun someoneWhoLeavesIsNotBlamed() {
        val round = round(Level.HERO)
        var t = 0f
        val events = mutableListOf<BeatEvent>()
        while (!round.over) {
            events += round.update(t, emptyList())
            t += 1f / 40
        }
        assertTrue(events.none { it is BeatEvent.Missed || it is BeatEvent.LostHeart })
    }

    @Test
    fun kidPlaysTheLoudestNinetySeconds() {
        val part = Patterns.part(map(0.5f, 240f, loudFrom = 100f), Level.KID)
        assertTrue("$part", part.from in 97f..103f)
        assertTrue(part.to - part.from < 92f)
    }
}
