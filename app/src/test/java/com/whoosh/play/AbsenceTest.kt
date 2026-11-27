package com.whoosh.play

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Point
import com.whoosh.game.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AbsenceTest {
    private val dt = 1f / 30

    private fun player(slot: Int, x: Float) =
        Player(slot, Body(List(Joint.COUNT) { Point(Vec2(x, 0.5f), 1f) }), null, null)

    @Test
    fun aBlinkOfLostTrackingCallsNobodyBack() {
        val absence = Absence(2)
        absence.update(dt, listOf(player(0, 0.6f), player(1, 1.2f)))
        repeat(10) { absence.update(dt, listOf(player(1, 1.2f))) }
        assertTrue(absence.missing().isEmpty())
    }

    @Test
    fun aPlayerGoneAMomentIsCalledBackWhereTheyStood() {
        val absence = Absence(2)
        absence.update(dt, listOf(player(0, 0.6f), player(1, 1.2f)))
        repeat(30) { absence.update(dt, listOf(player(1, 1.2f))) }
        val (slot, at) = absence.missing().single()
        assertEquals(0, slot)
        assertEquals(0.6f, at.x, 0.001f)
        absence.update(dt, listOf(player(0, 0.7f), player(1, 1.2f)))
        assertTrue(absence.missing().isEmpty())
    }

    @Test
    fun somebodyNeverSeenIsNotCalled() {
        val absence = Absence(2)
        repeat(60) { absence.update(dt, listOf(player(0, 0.6f))) }
        assertTrue(absence.missing().isEmpty())
    }
}
