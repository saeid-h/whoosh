package com.whoosh.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoChoiceTest {
    private val dt = 1f / 60

    private fun AutoChoice.run(seconds: Float, present: Boolean = true, deciding: Boolean = false): Int =
        (1..(seconds * 60).toInt()).count { update(dt, present, deciding) }

    @Test
    fun aDefaultChoosesItselfOnceAfterTenSeconds() {
        val auto = AutoChoice()
        assertEquals(0, auto.run(9.9f))
        assertEquals(1, auto.run(5f))
    }

    @Test
    fun aHandOnAChoiceStartsTheWaitOver() {
        val auto = AutoChoice()
        auto.run(8f)
        auto.run(0.5f, deciding = true)
        assertEquals(0f, auto.part, 0f)
        assertEquals(0, auto.run(9.9f))
        assertEquals(1, auto.run(0.2f))
    }

    @Test
    fun nobodyThereChoosesNothing() = assertEquals(0, AutoChoice().run(60f, present = false))

    @Test
    fun aPlayerWhoLeavesAndComesBackKeepsTheWait() {
        val auto = AutoChoice()
        auto.run(6f)
        auto.run(3f, present = false)
        assertTrue(auto.part > 0.5f)
        assertEquals(1, auto.run(4.1f))
    }
}
