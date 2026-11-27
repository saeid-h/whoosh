package com.whoosh.freeze

import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Vec2
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreezeRoundTest {
    private val dt = 1f / 30
    private val dancing = listOf(Shape.STAR.pose, Shape.STRONG.pose, Shape.SCARECROW.pose, resting)

    /**
     * Players who dance while the music plays and, during a freeze, strike the pose after [after] seconds
     * if [able]. Returns the round, its stars and everything that happened.
     */
    private fun play(
        level: Level,
        seed: Int,
        people: Int = 1,
        after: Float = 0.5f,
        able: (Int) -> Boolean = { true },
        dances: Boolean = true,
        here: (Int, Int) -> Boolean = { _, _ -> true },
    ): Triple<FreezeRound, Int?, List<Happening>> {
        val round = FreezeRound(level, people, Random(seed))
        val seen = mutableListOf<Happening>()
        var stars: Int? = null
        var frame = 0
        var since = 0f
        var freezes = 0
        while (!round.over && frame < 200 * 30) {
            frame++
            since = if (round.freezing) since + dt else 0f
            val players = (0 until people).filter { here(it, freezes) }.map { slot ->
                val pose = when {
                    round.freezing && since >= after && able(freezes) -> round.pose!!
                    round.freezing -> resting
                    dances -> dancing[(frame / 6) % dancing.size]
                    else -> resting
                }
                player(slot, dancer(pose, Vec2(0.5f + slot * 0.8f, 0.4f)))
            }
            for (event in round.update(dt, players)) {
                seen += event
                if (event is Happening.Freeze) freezes++
                if (event is Happening.Over) stars = event.stars
            }
        }
        return Triple(round, stars, seen)
    }

    @Test
    fun dancingAndFreezingEveryTimeGivesThreeStars() {
        for (level in Level.entries) for (seed in 1..5) assertEquals("$level $seed", 3, play(level, seed).second)
    }

    @Test
    fun aKidWhoOnlyDancesStillGetsAStarAndTheRoundEnds() {
        val (round, stars, seen) = play(Level.KID, 1, able = { false })
        assertEquals(1, stars)
        assertEquals(round.feel.freezes, seen.count { it is Happening.Freeze })
    }

    @Test
    fun aHeroWhoNeverFreezesLosesTheirHearts() {
        val (round, stars, seen) = play(Level.HERO, 1, able = { false })
        assertEquals(0, stars)
        assertEquals(3, seen.count { it is Happening.Freeze })
        assertEquals(0, round.hearts)
    }

    @Test
    fun aKidMayTakeTheirTimeAndAHeroMayNot() {
        assertEquals(3, play(Level.KID, 2, after = 3.5f).second)
        assertTrue(play(Level.HERO, 2, after = 3.5f).first.hearts < 3)
    }

    @Test
    fun aPosePassedThroughDoesNotCount() {
        val round = FreezeRound(Level.KID, 1, Random(3))
        val still = listOf(player(0, dancer(resting)))
        while (!round.freezing) round.update(dt, still)
        val pose = round.pose!!
        val flick = round.update(dt, listOf(player(0, dancer(pose))))
        assertTrue(flick.none { it is Happening.Frozen })
        repeat(10) { round.update(dt, listOf(player(0, dancer(pose)))) }
        assertTrue(round.frozen[0])
    }

    @Test
    fun theMusicGoesOnAsSoonAsEverybodyIsFrozen() {
        val (_, _, seen) = play(Level.KID, 4, people = 2, after = 0.5f)
        val freeze = seen.indexOfFirst { it is Happening.Freeze }
        val next = seen.drop(freeze).indexOfFirst { it is Happening.Dance } + freeze
        assertEquals(2, seen.subList(freeze, next).count { it is Happening.Frozen })
    }

    @Test
    fun aPartyOfFourWithTwoThereCanStillWinThreeStars() {
        val (_, stars, _) = play(Level.KID, 3, people = 4, here = { slot, _ -> slot == 1 || slot == 2 })
        assertEquals(3, stars)
    }

    @Test
    fun somebodyWhoSteppedOutIsNotBlamed() {
        // The second player is away for the first three freezes.
        val (_, _, seen) = play(Level.HERO, 5, people = 2, here = { slot, freezes -> slot == 0 || freezes > 3 })
        assertTrue(seen.none { it is Happening.TooLate })
    }

    @Test
    fun neverTheSamePoseTwiceInARow() {
        for (seed in 1..10) {
            val poses = play(Level.KID, seed).third.filterIsInstance<Happening.Freeze>().map { it.pose }
            poses.zipWithNext().forEach { (a, b) -> assertTrue(a != b) }
        }
    }

    @Test
    fun theSongIsLongEnoughForAllTheDancing() {
        val round = FreezeRound(Level.HERO, 1, Random(1))
        assertEquals(round.feel.freezes, round.dances.size)
        assertTrue(round.danceSeconds in 30f..70f)
    }

    @Test
    fun nobodyThereFreezesNobodyAndBlamesNobody() {
        val round = FreezeRound(Level.HERO, 1, Random(1))
        val seen = mutableListOf<Happening>()
        repeat(120 * 30) { seen += round.update(dt, emptyList<Player>()) }
        assertTrue(seen.none { it is Happening.TooLate })
    }
}
