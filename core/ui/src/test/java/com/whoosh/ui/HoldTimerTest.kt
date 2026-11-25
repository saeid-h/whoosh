package com.whoosh.ui

import com.whoosh.game.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldTimerTest {
    private val at = Vec2(0.5f, 0.5f)
    private val off = Vec2(0.9f, 0.9f)
    private val dt = 1f / 60

    /** A target that appeared while no hand was on it. */
    private fun ready() = HoldTimer().apply { update(dt, emptyList(), at, 0.1f) }

    private fun HoldTimer.run(seconds: Float, hand: Vec2?): Int =
        (1..(seconds * 60).toInt()).count { update(dt, listOfNotNull(hand), at, 0.1f) }

    @Test
    fun holdingChoosesExactlyOnce() = assertEquals(1, ready().run(3f, at))

    @Test
    fun passingOverDoesNotChoose() {
        val timer = ready()
        repeat(10) {
            assertEquals(0, timer.run(0.5f, at))
            assertEquals(0, timer.run(0.5f, off))
        }
    }

    @Test
    fun aShortWobbleOrLostHandKeepsTheHold() {
        val timer = ready()
        timer.run(0.8f, at)
        timer.run(0.1f, null)
        assertTrue(timer.part > 0.5f)
        assertEquals(1, timer.run(0.6f, at))
    }

    @Test
    fun nobodyChoosesNothing() = assertFalse(HoldTimer().run(5f, null) > 0)

    @Test
    fun aHandLeftOverFromTheLastChoiceMustLeaveFirst() {
        val timer = HoldTimer()
        assertEquals(0, timer.run(4f, at))
        timer.run(0.1f, off)
        assertEquals(1, timer.run(2f, at))
    }
}
