package com.whoosh.tracking

import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import kotlin.math.abs
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingLogicTest {
    private val dt = 1f / 40

    @Test
    fun filterCalmsARestingHand() {
        val random = Random(1)
        val filter = OneEuroFilter(1.7f, 8f)
        val raw = List(400) { 0.5f + (random.nextFloat() - 0.5f) * 0.01f }
        val smooth = raw.map { filter.filter(it, dt) }.drop(40)
        fun wobble(v: List<Float>) = v.zipWithNext().map { (a, b) -> abs(a - b) }.average()
        assertTrue(wobble(smooth) < wobble(raw.drop(40)) * 0.5)
    }

    @Test
    fun filterStaysWithinThirtyMillisecondsOfASwing() {
        val filter = OneEuroFilter(1.7f, 8f)
        val speed = 3f
        var lag = 0f
        repeat(16) { lag = it * dt * speed - filter.filter(it * dt * speed, dt) }
        assertTrue("lag ${lag / speed * 1000} ms", lag / speed < 0.03f)
    }

    @Test
    fun aHandLostInMidSwingKeepsGoingThenDisappears() {
        val tracker = HandTracker(Side.LEFT)
        repeat(6) { tracker.update(person(0.8f, leftWrist = Vec2(0.4f + it * 0.05f, 0.5f)), dt) }
        val guessed = tracker.update(person(0.8f, wristSeen = 0f), dt)
        assertNotNull(guessed)
        assertTrue(guessed!!.at.x > 0.65f)
        repeat(3) { assertNotNull(tracker.update(person(0.8f, wristSeen = 0f), dt)) }
        repeat(2) { tracker.update(person(0.8f, wristSeen = 0f), dt) }
        assertNull(tracker.update(person(0.8f, wristSeen = 0f), dt))
    }

    @Test
    fun playersKeepTheirSlotsWhenTheListOrderFlips() {
        val lock = PlayerLock(2)
        val child = person(0.5f, size = 0.13f)
        val adult = person(1.3f, size = 0.22f)
        repeat(20) { i ->
            val players = lock.update(if (i % 2 == 0) listOf(child, adult) else listOf(adult, child), dt)
            assertEquals(listOf(0, 1), players.map { it.slot })
            assertEquals(0.5f, players[0].body.shoulders.x, 0.01f)
        }
    }

    @Test
    fun oneReportedTwiceIsOnePlayer() {
        val players = PlayerLock(2).update(listOf(person(0.8f), person(0.82f)), dt)
        assertEquals(1, players.size)
    }

    @Test
    fun aBystanderBehindIsNotSeated() {
        val lock = PlayerLock(2)
        lock.update(listOf(person(0.6f, size = 0.2f)), dt)
        val players = lock.update(listOf(person(0.6f, size = 0.2f), person(1.4f, size = 0.06f)), dt)
        assertEquals(1, players.size)
    }

    @Test
    fun aBystanderDoesNotTakeOverWhileThePlayerIsBrieflyLost() {
        val lock = PlayerLock(1)
        lock.update(listOf(person(0.5f)), dt)
        assertTrue(lock.update(listOf(person(1.5f)), dt).isEmpty())
        assertEquals(1, lock.update(listOf(person(0.52f), person(1.5f)), dt).size)
    }

    @Test
    fun aPlayerGoneForTwoSecondsFreesTheSlot() {
        val lock = PlayerLock(1)
        lock.update(listOf(person(0.5f)), dt)
        repeat(82) { lock.update(emptyList(), dt) }
        assertEquals(1, lock.update(listOf(person(1.5f)), dt).size)
    }

    @Test
    fun framingMirrorsAndCrops() {
        val framing = Framing.widest(4f / 3)
        assertEquals(0.75f, framing.height, 0.001f)
        assertEquals(Stage.WIDTH, framing.toStage(0f, 0.5f).x, 0.001f)
        assertEquals(0f, framing.toStage(1f, 0.5f).x, 0.001f)
        assertEquals(0.5f, framing.toStage(0.5f, 0.5f).y, 0.001f)
    }

    @Test
    fun framingLeavesRoomAboveTheHighestHead() {
        val framing = Framing.around(4f / 3, headTops = listOf(0.35f, 0.2f), shoulderWidths = listOf(0.1f, 0.12f))
        assertTrue(framing.top < 0.2f)
        assertTrue(framing.top >= 0f)
        assertTrue(framing.top + framing.height <= 1.0001f)
    }

    @Test
    fun eachPlayerIsLookedForOnTheirOwnSide() {
        val view = Framing.widest(4f / 3)
        assertEquals(listOf(view), view.zones(1))
        val (first, second) = view.zones(2)
        assertEquals(0f, first.left, 0.001f)
        assertEquals(1f, second.left + second.width, 0.001f)
        assertTrue("no gap in the middle", second.left < first.left + first.width)
        assertTrue("neither sees past the middle by much", first.width < 0.6f)
    }
}
