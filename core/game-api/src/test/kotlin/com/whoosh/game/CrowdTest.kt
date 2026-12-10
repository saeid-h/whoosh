package com.whoosh.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrowdTest {
    private fun at(slot: Int, x: Float) =
        Player(slot, Body(List(Joint.COUNT) { Point(Vec2(x, 0.5f), 1f) }), null, null)

    @Test
    fun oneAloneHasTheWholeStage() {
        val zones = Crowd.zones(listOf(at(0, 0.4f)), 4, 0.04f)
        assertEquals(0.04f, zones.getValue(0).first, 1e-6f)
        assertEquals(Stage.WIDTH - 0.04f, zones.getValue(0).second, 1e-6f)
    }

    @Test
    fun partsFollowWhereEachStandsNotTheirNumber() {
        // Player 3 stands on the left, player 0 on the right.
        val zones = Crowd.zones(listOf(at(0, 1.4f), at(3, 0.3f), at(1, 0.9f)), 4, 0f)
        assertEquals(0f, zones.getValue(3).first, 1e-6f)
        assertEquals(0.6f, zones.getValue(3).second, 1e-6f)
        assertEquals(0.6f, zones.getValue(1).first, 1e-6f)
        assertEquals(1.15f, zones.getValue(1).second, 1e-6f)
        assertEquals(Stage.WIDTH, zones.getValue(0).second, 1e-6f)
    }

    @Test
    fun noPartsOverlapAndTheyCoverTheStage() {
        val zones = Crowd.zones(listOf(at(0, 0.2f), at(1, 0.7f), at(2, 1.1f), at(3, 1.6f)), 4, 0f)
            .values.sortedBy { it.first }
        assertEquals(0f, zones.first().first, 1e-6f)
        assertEquals(Stage.WIDTH, zones.last().second, 1e-6f)
        zones.zipWithNext().forEach { (a, b) -> assertEquals(a.second, b.first, 1e-6f) }
    }

    @Test
    fun somethingTooWideForAZoneGoesInItsMiddle() {
        assertEquals(0.5f, Crowd.fit(0.1f, 0.4f to 0.6f, 0.3f), 1e-6f)
        assertEquals(0.5f, Crowd.fit(0.5f, 0.2f to 1.0f, 0.1f), 1e-6f)
        assertEquals(0.9f, Crowd.fit(1.2f, 0.2f to 1.0f, 0.1f), 1e-6f)
    }

    @Test
    fun somebodyNotInTheRoundIsLeftOut() {
        val zones = Crowd.zones(listOf(at(0, 0.5f), at(2, 1.2f)), 2, 0f)
        assertTrue(2 !in zones)
        assertEquals(1, Crowd.present(listOf(at(0, 0.5f), at(2, 1.2f)), 2))
        assertEquals(1, Crowd.present(emptyList(), 4))
    }
}
