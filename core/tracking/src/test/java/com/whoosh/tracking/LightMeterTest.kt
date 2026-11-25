package com.whoosh.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LightMeterTest {
    private fun LightMeter.run(gain: Int, seconds: Int, start: Int): Int =
        (0 until seconds * 10).count { update(gain, (start * 10L + it) * 100_000_000L + 1) }

    @Test
    fun darknessSlowsDownOnceAndLightSpeedsUpAgain() {
        val meter = LightMeter()
        assertEquals(1, meter.run(3200, 5, 0))
        assertEquals(30, meter.fps)
        assertEquals(1, meter.run(400, 5, 5))
        assertEquals(60, meter.fps)
    }

    @Test
    fun theGainAfterSlowingDownDoesNotBounceBack() {
        val meter = LightMeter()
        meter.run(3200, 5, 0)
        assertEquals(0, meter.run(1600, 10, 5))
    }

    @Test
    fun aShortShadowChangesNothing() {
        val meter = LightMeter()
        assertEquals(0, meter.run(3200, 1, 0))
        assertFalse(meter.update(200, 1_200_000_000L))
        assertEquals(0, meter.run(3200, 1, 2))
    }
}
