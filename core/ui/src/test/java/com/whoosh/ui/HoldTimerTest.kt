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

    private fun HoldTimer.run(seconds: Float, hand: Vec2?): Int =
        (1..(seconds * 60).toInt()).count { update(dt, listOfNotNull(hand), at, 0.1f) }

    @Test
    fun holdingChoosesExactlyOnce() = assertEquals(1, HoldTimer().run(3f, at))

    @Test
    fun passingOverDoesNotChoose() {
        val timer = HoldTimer()
        repeat(10) {
            assertEquals(0, timer.run(0.5f, at))
            assertEquals(0, timer.run(0.5f, off))
        }
    }

    @Test
    fun aShortWobbleOrLostHandKeepsTheHold() {
        val timer = HoldTimer()
        timer.run(0.8f, at)
        timer.run(0.1f, null)
        assertTrue(timer.part > 0.5f)
        assertEquals(1, timer.run(0.6f, at))
    }

    @Test
    fun nobodyChoosesNothing() = assertFalse(HoldTimer().run(5f, null) > 0)
}
