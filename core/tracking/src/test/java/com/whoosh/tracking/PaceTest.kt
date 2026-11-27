package com.whoosh.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class PaceTest {
    private fun Pace.handled(seconds: Int, players: Int): Int {
        // A camera at 60: which pictures are looked at?
        var last = 0L
        var count = 0
        for (i in 1..seconds * 60) {
            val now = i * 16_666_667L
            if (!due(now - last)) continue
            update((now - last) / 1e9f, players)
            last = now
            count++
        }
        return count / seconds
    }

    @Test
    fun aRoundGetsEveryPicture() = assertEquals(60, Pace().apply { lively = true }.handled(10, 1))

    @Test
    fun menusAndAHotPhoneGetHalf() {
        assertEquals(30, Pace().handled(10, 1))
        assertEquals(30, Pace().apply { lively = true; heat = 2 }.handled(10, 1))
    }

    @Test
    fun aPartyNeverGetsFullSpeed() = assertEquals(30, Pace(party = true).apply { lively = true }.handled(10, 4))

    @Test
    fun aSeverelyHotPhoneGetsAQuarterAndSearchesLess() {
        val pace = Pace().apply { lively = true; heat = 3 }
        assertEquals(15, pace.handled(10, 1))
        assertEquals(1_000_000_000L, pace.searchEveryNs)
        assertEquals(330_000_000L, Pace().apply { heat = 2 }.searchEveryNs)
    }

    @Test
    fun anEmptyRoomGetsFewAndWakesAtOnce() {
        val pace = Pace().apply { lively = true }
        pace.handled(20, 0)
        assertEquals(10, pace.wanted)
        pace.update(0.1f, 1)
        assertEquals(60, pace.wanted)
    }

    @Test
    fun aPlayerBrieflyOutOfSightCostsNothing() {
        val pace = Pace().apply { lively = true }
        pace.handled(5, 0)
        assertEquals(60, pace.wanted)
    }
}
