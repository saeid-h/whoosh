package com.whoosh.run

import com.whoosh.game.Level
import com.whoosh.game.Player
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RunRoundTest {
    private val dt = 1f / 30
    private val home = 0.8f
    private val size = 0.2f
    private val lane = size * 1.3f

    /** A runner who, when [able], does what the next thing at their feet asks, and runs in place [running]. */
    private fun play(
        level: Level,
        seed: Int,
        able: (Thing) -> Boolean = { true },
        running: Boolean = true,
    ): Pair<RunRound, Int?> {
        val round = RunRound(level, 1, Random(seed))
        var stars: Int? = null
        var frame = 0
        var at = Lane.MIDDLE
        while (!round.over && frame < 100 * 30) {
            frame++
            val next = round.things.filter { it.arrives - round.time < 0.3f }.minByOrNull { it.arrives }
            val doing = next?.takeIf(able)
            if (doing?.kind == Kind.PUDDLE && at in doing.lanes) at = Lane.entries.first { it !in doing.lanes }
            if (doing?.kind == Kind.DROP) at = doing.lanes.first()
            val knee = if (running) (if ((frame / 5) % 2 == 0) 0.4f else -0.4f) else 0f
            val body = runner(
                home + at.offset * lane, size = size, knee = knee,
                up = if (doing?.kind == Kind.HURDLE) 0.6f else 0f,
                down = if (doing?.kind == Kind.BAR) 1.1f else 0f,
            )
            round.update(dt, listOf(player(0, body))).filterIsInstance<Happening.Over>().firstOrNull()?.let { stars = it.stars }
        }
        return round to stars
    }

    @Test
    fun doingEverythingGivesThreeStars() {
        for (level in Level.entries) for (seed in 1..5) assertEquals("$level $seed", 3, play(level, seed).second)
    }

    @Test
    fun aKidWhoDoesHalfStillGetsTwoStarsOrMore() {
        for (seed in 1..5) {
            val stars = play(Level.KID, seed, able = { it.id % 2 == 0 }).second!!
            assertTrue("seed $seed: $stars", stars >= 2)
        }
    }

    @Test
    fun aKidWhoStandsStillGetsAStarAndTheRoundStillEnds() {
        for (seed in 1..5) {
            val (round, stars) = play(Level.KID, seed, able = { false }, running = false)
            assertEquals(1, stars)
            assertTrue(round.time >= 60f)
        }
    }

    @Test
    fun aHeroWhoStandsStillLosesTheirHeartsEarly() {
        val (round, stars) = play(Level.HERO, 1, able = { false }, running = false)
        assertEquals(0, stars)
        assertTrue("ended at ${round.time}", round.time < 30f)
    }

    @Test
    fun twoThingsNeverReachTheFeetTogether() {
        val round = RunRound(Level.HERO, 1, Random(3))
        val seen = mutableListOf<Thing>()
        repeat(60 * 30) {
            round.update(dt, listOf(player(0, runner(home, size = size))))
                .filterIsInstance<Happening.Appeared>().forEach { seen += it.what }
        }
        seen.sortedBy { it.arrives }.zipWithNext().forEach { (a, b) -> assertTrue("${a.arrives} ${b.arrives}", b.arrives - a.arrives >= 0.89f) }
    }

    @Test
    fun aPuddleLiesWhereTheRunnerIs() {
        val round = RunRound(Level.KID, 1, Random(7))
        val right = runner(home + lane * 1.2f, size = size)
        repeat(30) { round.update(dt, listOf(player(0, runner(home, size = size)))) }
        val puddles = mutableListOf<Thing>()
        // A few seconds: standing aside for long slowly becomes the new middle.
        repeat(6 * 30) {
            round.update(dt, listOf(player(0, right))).filterIsInstance<Happening.Appeared>()
                .filter { it.what.kind == Kind.PUDDLE }.forEach { puddles += it.what }
        }
        assertTrue(puddles.isNotEmpty())
        assertTrue(puddles.all { Lane.RIGHT in it.lanes })
    }

    @Test
    fun aPartyOfFourWithTwoThereCanStillWinThreeStars() {
        val round = RunRound(Level.KID, 4, Random(5))
        var stars: Int? = null
        var frame = 0
        val lanes = arrayOf(Lane.MIDDLE, Lane.MIDDLE, Lane.MIDDLE, Lane.MIDDLE)
        while (!round.over && frame < 100 * 30) {
            frame++
            val players = listOf(1, 3).map { slot ->
                val next = round.things.filter { it.slot == slot && it.arrives - round.time < 0.3f }.minByOrNull { it.arrives }
                if (next?.kind == Kind.PUDDLE && lanes[slot] in next.lanes) lanes[slot] = Lane.entries.first { it !in next.lanes }
                if (next?.kind == Kind.DROP) lanes[slot] = next.lanes.first()
                val home = 0.3f + slot * 0.4f
                player(slot, runner(
                    home + lanes[slot].offset * lane, size = size, knee = if ((frame / 5) % 2 == 0) 0.4f else -0.4f,
                    up = if (next?.kind == Kind.HURDLE) 0.6f else 0f, down = if (next?.kind == Kind.BAR) 1.1f else 0f,
                ))
            }
            round.update(dt, players).filterIsInstance<Happening.Over>().firstOrNull()?.let { stars = it.stars }
        }
        assertEquals(3, stars)
    }

    @Test
    fun aMissingRunnerGetsNothingThrownAtThem() {
        val round = RunRound(Level.KID, 2, Random(1))
        val alone: List<Player> = listOf(player(0, runner(home, size = size)))
        val slots = mutableSetOf<Int>()
        repeat(20 * 30) { round.update(dt, alone).filterIsInstance<Happening.Appeared>().forEach { slots += it.what.slot } }
        assertEquals(setOf(0), slots)
    }
}
