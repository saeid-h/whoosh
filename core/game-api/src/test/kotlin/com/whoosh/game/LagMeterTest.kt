package com.whoosh.game

import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LagMeterTest {
    private val second = 1_000_000_000L
    private val beats = List(8) { (it + 1) * second }

    @Test
    fun measuresDelayFromUnsteadyClaps() {
        val random = Random(3)
        val meter = LagMeter(beats)
        beats.forEach { meter.clap(it + 240_000_000L + random.nextLong(-50_000_000L, 50_000_000L)) }
        val result = meter.result()
        assertNotNull(result)
        assertTrue(abs(result!!.delayMs - 240) < 35)
        assertEquals(8, result.claps)
    }

    @Test
    fun aStrayClapAndAMissedBeatDoNotSpoilIt() {
        val meter = LagMeter(beats)
        beats.drop(1).forEach { meter.clap(it + 180_000_000L) }
        meter.clap(beats[3] + 600_000_000L)
        assertEquals(180, meter.result()!!.delayMs)
    }

    @Test
    fun tooFewOrRandomClapsGiveNoNumber() {
        assertNull(LagMeter(beats).apply { clap(beats[0] + second / 5) }.result())
        val random = Random(5)
        assertNull(
            LagMeter(beats).apply { beats.forEach { clap(it + random.nextLong(-150, 750) * 1_000_000) } }
                .result()
        )
    }

    @Test
    fun clapTimeIsWhenTheHandsWereClosest() {
        val detector = ClapDetector()
        val apart = listOf(2f, 1.6f, 1.2f, 0.8f, 0.5f, 0.4f, 0.6f, 1f, 1.5f, 2f)
        val found = (apart + apart).mapIndexedNotNull { i, d -> detector.update(player(d), i * 25L) }
        assertEquals(listOf(5 * 25L, 15 * 25L), found)
    }

    @Test
    fun handsRestingTogetherAreNotClaps() {
        val detector = ClapDetector()
        assertTrue(List(50) { detector.update(player(0.3f), it * 25L) }.all { it == null })
    }

    private fun player(apartInScales: Float): Player {
        val points = MutableList(Joint.COUNT) { Point(Vec2(0.8f, 0.5f), 1f) }
        points[Joint.LEFT_SHOULDER] = Point(Vec2(0.7f, 0.5f), 1f)
        points[Joint.RIGHT_SHOULDER] = Point(Vec2(0.9f, 0.5f), 1f)
        val body = Body(points)
        val half = apartInScales * body.scale / 2
        fun hand(side: Side, x: Float) = Vec2(x, 0.5f).let { Hand(side, it, it, Vec2(0f, 0f)) }
        return Player(0, body, hand(Side.LEFT, 0.8f - half), hand(Side.RIGHT, 0.8f + half))
    }
}
