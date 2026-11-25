package com.whoosh.game

import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SlashDetectorTest {
    private val dt = 1f / 40
    private val scale = 0.2f

    private fun feed(xs: List<Float>): Int {
        val detector = SlashDetector(minSpeed = 1.5f)
        return xs.zipWithNext().count { (a, b) ->
            val hand = Hand(Side.LEFT, Vec2(a, 0.5f), Vec2(b, 0.5f), Vec2((b - a) / dt, 0f))
            detector.update(hand, scale)
        }
    }

    @Test
    fun twentySwingsWithPausesCountTwenty() {
        val swing = List(10) { it * 0.05f }
        val rest = List(8) { 0.45f }
        val xs = List(20) { if (it % 2 == 0) swing + rest else swing.reversed() + List(8) { 0f } }
        assertEquals(20, feed(xs.flatten()))
    }

    @Test
    fun backAndForthWithoutPauseCountsEachDirection() {
        // A hand slows to a stop at each turn, like a real swing.
        val xs = List(200) { 0.4f * sin(2 * PI * it * dt).toFloat() }
        // Five periods from the centre: a quarter, nine half swings, a quarter.
        assertEquals(11, feed(xs))
    }

    @Test
    fun slowDriftAndJitterDoNotCount() {
        assertEquals(0, feed(List(200) { it * 0.004f }))
        assertEquals(0, feed(List(200) { if (it % 2 == 0) 0f else 0.012f }))
    }

    @Test
    fun aLostHandEndsTheSwing() {
        val detector = SlashDetector(1.5f)
        detector.update(Hand(Side.LEFT, Vec2(0f, 0f), Vec2(0.05f, 0f), Vec2(2f, 0f)), scale)
        detector.update(null, scale)
        assertFalse(detector.active)
    }
}
