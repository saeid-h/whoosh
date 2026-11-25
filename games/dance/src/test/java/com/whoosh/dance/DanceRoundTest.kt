package com.whoosh.dance

import com.whoosh.game.Body
import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Point
import com.whoosh.game.Side
import com.whoosh.game.Vec2
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DanceRoundTest {
    private val period = 0.52f
    private val songBeats = generateSequence(2f) { it + period }.takeWhile { it < 92f }.toList()

    private fun round(level: Level, people: Int = 1, seed: Int = 1) =
        DanceRound(Dance.plan(songBeats, level, people, Random(seed)), level, people)

    private fun player(slot: Int, pose: Pose?, size: Float = 0.18f): Player {
        val x = 0.5f + slot * 0.8f
        val points = MutableList(Joint.COUNT) { Point(Vec2(x, 0.5f), 1f) }
        points[Joint.LEFT_SHOULDER] = Point(Vec2(x - size / 2, 0.5f), 1f)
        points[Joint.RIGHT_SHOULDER] = Point(Vec2(x + size / 2, 0.5f), 1f)
        fun hand(side: Side, at: Vec2?) =
            at?.let { Hand(side, it, Vec2(x, 0.5f) + it * size, Vec2(0f, 0f)) }
        return Player(slot, Body(points), hand(Side.LEFT, pose?.left), hand(Side.RIGHT, pose?.right))
    }

    private val still = Pose(Vec2(-0.6f, 0.9f), Vec2(0.6f, 0.9f))

    /** The pose the hero shows at [time], also between beats. */
    private fun shown(round: DanceRound, time: Float): Pose {
        val beat = round.beats.lastOrNull { it.time <= time && it.move != null } ?: return still
        return beat.move!!.at(beat.into + (time - beat.time) / (beat.until - beat.time))
    }

    private fun play(round: DanceRound, people: Int = 1, pose: (Int, Float) -> Pose?): List<DanceEvent> {
        val all = mutableListOf<DanceEvent>()
        var t = 0f
        while (!round.over && t < 200f) {
            val players = (0 until people).mapNotNull { slot -> pose(slot, t)?.let { player(slot, it) } }
            all += round.update(t, players)
            t += 1f / 40
        }
        assertTrue("round ends", round.over)
        return all
    }

    private fun stars(events: List<DanceEvent>) = events.filterIsInstance<DanceEvent.Over>().single().stars

    private fun grow(pose: Pose, k: Float, random: Random? = null): Pose {
        fun off() = random?.let { Vec2(it.nextFloat() - 0.5f, it.nextFloat() - 0.5f) * 0.12f } ?: Vec2(0f, 0f)
        return Pose(pose.left * k + off(), pose.right * k + off())
    }

    @Test
    fun theRoundHasAllSectionsInOrderAndFillsTheSong() {
        for (level in Level.entries) for (people in 1..2) {
            val beats = Dance.plan(songBeats, level, people, Random(1))
            assertEquals(Section.entries.toList(), beats.map { it.part }.distinct())
            assertTrue(beats.zipWithNext().all { (a, b) -> a.until == b.time })
            assertTrue("length ${beats.last().until}", beats.last().until > 84f)
            val seconds = Section.entries.associateWith { s -> beats.count { it.part == s } * period }
            for (s in Section.entries) assertTrue("$s ${seconds[s]}", abs(seconds.getValue(s) - s.seconds) < 5f)
        }
    }

    @Test
    fun everyShownMoveIsAnsweredAsShown() {
        for (level in Level.entries) {
            val copy = Dance.plan(songBeats, level, 1, Random(3)).filter { it.part == Section.COPY }
            for (turn in copy.chunked(8)) {
                assertEquals(List(4) { Doing.WATCH } + List(4) { Doing.ANSWER }, turn.map { it.doing })
                assertEquals(turn.take(4).map { it.move to it.into }, turn.drop(4).map { it.move to it.into })
            }
        }
    }

    @Test
    fun kidGetsOneEasyMoveAtATimeAndNoMoveTwiceInARow() {
        val kid = Dance.plan(songBeats, Level.KID, 1, Random(5))
        assertTrue(kid.all { it.move == null || !it.move!!.hard })
        assertTrue(Dance.plan(songBeats, Level.HERO, 1, Random(5)).any { it.move?.hard == true })
        val shown = kid.filter { it.doing == Doing.WATCH }.chunked(4).map { it.map { b -> b.move }.distinct().single() }
        assertTrue(shown.zipWithNext().none { (a, b) -> a == b })
    }

    @Test
    fun dancingExactlyIsThreeStarsInBothLevels() {
        for (level in Level.entries) {
            val round = round(level)
            val events = play(round) { _, t -> shown(round, t) }
            assertTrue("$level ${round.colour}", round.colour > 0.95f)
            assertEquals(3, stars(events))
        }
    }

    @Test
    fun aChildWhoIsLateSmallAndWobblyStillGetsTwoStars() {
        for (seed in 1..5) for (late in listOf(0.2f, 0.45f)) {
            val round = round(Level.KID, seed = seed)
            val random = Random(seed)
            val events = play(round) { _, t -> grow(shown(round, t - late), 0.55f, random) }
            assertTrue("late $late: ${round.colour}", stars(events) >= 2)
        }
    }

    @Test
    fun heroWantsBetterTimingThanKid() {
        fun colour(level: Level) = round(level).let { r -> play(r) { _, t -> shown(r, t - 0.42f) }; r.colour }
        assertTrue(colour(Level.KID) > colour(Level.HERO) + 0.2f)
    }

    @Test
    fun standingStillWinsNothingButKidIsNotLost() {
        val random = Random(1)
        val round = round(Level.KID)
        val events = play(round) { _, _ -> grow(still, 1f, random) }
        assertTrue("${round.colour}", round.colour < 0.02f)
        assertEquals(1, stars(events))
        val hero = round(Level.HERO)
        val lost = play(hero) { _, _ -> still }
        assertEquals(0, hero.hearts)
        assertEquals(0, stars(lost))
    }

    @Test
    fun dancingOnlyOneThingIsNotTheFullPicture() {
        for (seed in 1..5) {
            val round = round(Level.KID, seed = seed)
            play(round) { _, t -> Move.PUMP.at(t / period) }
            assertTrue("$seed ${round.colour}", round.colour < 0.85f)
        }
    }

    @Test
    fun anyDancingCountsInTheFreeSections() {
        val round = round(Level.KID)
        val events = play(round) { _, t ->
            Pose(Vec2(-0.8f, 0.4f * sin(t * 5)), Vec2(0.8f, 0.1f))
        }
        val free = events.filterIsInstance<DanceEvent.Good>().count { it.free }
        assertEquals(round.beats.count { it.part.free }, free)
    }

    @Test
    fun watchingIsNotJudged() {
        val round = round(Level.HERO)
        val events = play(round) { _, t ->
            val beat = round.beats.lastOrNull { it.time <= t }
            if (beat?.doing == Doing.WATCH) still else shown(round, t)
        }
        assertEquals(3, stars(events))
    }

    @Test
    fun twoPlayersTakeTurnsToLead() {
        for (level in Level.entries) {
            val round = round(level, people = 2)
            assertEquals(setOf(null, 0, 1), round.beats.map { it.leader }.toSet())
            // Each makes up their own move and does the other's one turn later.
            val own = listOf(Move.FLAP, Move.PUMP)
            val events = play(round, people = 2) { slot, t ->
                val beat = round.beats.lastOrNull { it.time <= t }
                val leader = beat?.leader
                when {
                    leader == null -> shown(round, t)
                    beat.doing == Doing.WATCH && slot != leader -> still
                    beat.doing == Doing.ANSWER && slot == leader -> still
                    else -> own[leader].at((t - round.beats.first { it.leader == leader && it.time <= t }.time) / period)
                }
            }
            assertTrue("$level ${round.colour}", round.colour > 0.9f)
            assertEquals(3, stars(events))
            assertTrue(round.score.all { it > 40 })
        }
    }

    @Test
    fun aFollowerWhoStandsStillGetsNothingForALeadersMove() {
        val round = round(Level.KID, people = 2)
        val events = play(round, people = 2) { slot, t -> if (slot == 0) Move.FLAP.at(t / period) else still }
        assertTrue(events.filterIsInstance<DanceEvent.Good>().none { it.slot == 1 })
    }

    @Test
    fun whoeverStepsOutLosesNoHearts() {
        val round = round(Level.HERO)
        play(round) { _, _ -> null }
        assertEquals(3, round.hearts)
        assertFalse(round.colour > 0f)
    }

    @Test
    fun oneSeenHandIsEnough() {
        val round = round(Level.KID)
        val all = mutableListOf<DanceEvent>()
        var t = 0f
        while (!round.over) {
            val whole = player(0, shown(round, t))
            all += round.update(t, listOf(Player(0, whole.body, whole.left, null)))
            t += 1f / 40
        }
        assertTrue("${round.colour}", stars(all) == 3)
    }

    @Test
    fun movesAreBigInReachAndDifferent() {
        for (move in Move.entries) {
            for (i in 0..20) {
                val pose = move.at(i / 10f)
                for ((hand, side) in listOf(pose.left to -0.5f, pose.right to 0.5f)) {
                    assertTrue("$move reach", (hand - Vec2(side, 0f)).length < 1.65f)
                    // Below the picture's lower edge and the pause button nothing can be seen or should be.
                    assertTrue("$move low", hand.y < 0.95f)
                }
            }
            val step = step(move)
            assertTrue("$move big", step.left!!.length >= 0.9f && step.right!!.length >= 0.9f)
        }
        for (a in Move.of(Level.KID)) for (b in Move.of(Level.KID)) if (a != b) {
            val match = step(a).against(step(b), 0.1f)!!
            // A wing that tips is a pump with longer arms; a child may do either.
            if (setOf(a, b) == setOf(Move.PUMP, Move.PLANE)) continue
            assertTrue("$a $b ${match.way} ${match.off}", abs(match.way) < 0.5f || match.off > 1.2f)
        }
    }

    private fun step(move: Move): Step {
        val (a, b) = move.at(0f) to move.at(1f)
        return Step.between(a.left, a.right, b.left, b.right)
    }
}
