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
        lock.update(emptyList(), listOf(person(0.5f)), dt)
        // The player's follower loses them; the search of the whole picture sees only someone else.
        assertTrue(lock.update(listOf(null), listOf(person(1.5f)), dt).isEmpty())
        assertTrue(lock.update(listOf(null), null, dt).isEmpty())
        val players = lock.update(listOf(person(0.53f)), listOf(person(0.53f), person(1.5f)), dt)
        assertEquals("the player, not the bystander", 0.53f, players.single().body.shoulders.x, 0.03f)
    }

    @Test
    fun aHelperRightBesideThePlayerIsNotTaken() {
        val lock = PlayerLock(1)
        val size = 0.2f
        lock.update(emptyList(), listOf(person(0.8f, size = size)), dt)
        // The follower switches to someone of the same size a little over a shoulder width away.
        val beside = person(0.8f + size * 1.2f, size = size)
        assertTrue(lock.update(listOf(beside), null, dt).isEmpty())
        // While the player is hidden a moment, the search sees only the helper: still not taken.
        repeat(8) { assertTrue(lock.update(listOf(null), listOf(beside), dt).isEmpty()) }
        val players = lock.update(listOf(person(0.81f, size = size)), listOf(beside), dt)
        assertEquals("the player again", 0.81f, players.single().body.shoulders.x, 0.03f)
    }

    @Test
    fun aFollowerFollowsAQuickStep() {
        val lock = PlayerLock(1)
        lock.update(emptyList(), listOf(person(0.8f)), dt)
        // Half a shoulder width in one picture, about 10 cm: a hop or a lean.
        assertEquals(1, lock.update(listOf(person(0.9f)), null, dt).size)
    }

    @Test
    fun someoneMuchBiggerOrSmallerIsNotThePlayer() {
        val lock = PlayerLock(1)
        lock.update(emptyList(), listOf(person(0.8f, size = 0.14f)), dt)
        assertTrue(lock.update(listOf(person(0.8f, size = 0.22f)), null, dt).isEmpty())
    }

    @Test
    fun aFollowerThatJumpsToSomeoneElseIsNotBelieved() {
        val lock = PlayerLock(1)
        lock.update(emptyList(), listOf(person(0.5f)), dt)
        assertTrue(lock.update(listOf(person(1.2f)), null, dt).isEmpty())
        assertTrue(lock.searching)
    }

    @Test
    fun aPlayerWhoCrossesToTheOtherSideKeepsTheirSlot() {
        val lock = PlayerLock(2)
        val child = 0.13f
        val adult = 0.22f
        lock.update(emptyList(), listOf(person(0.5f, size = child), person(1.3f, size = adult)), dt)
        // They walk past each other, each followed by their own follower. Where they overlap, they look
        // like one person and one of them is briefly lost; neither turns into the other.
        for (step in 0..40) {
            val c = 0.5f + step * 0.025f
            val a = 1.3f - step * 0.015f
            val players = lock.update(listOf(person(c, size = child), person(a, size = adult)), null, dt)
            players.firstOrNull { it.slot == 0 }?.let { assertEquals(c, it.body.shoulders.x, 0.05f) }
            players.firstOrNull { it.slot == 1 }?.let { assertEquals(a, it.body.shoulders.x, 0.05f) }
        }
        val end = lock.update(listOf(person(1.5f, size = child), person(0.7f, size = adult)), null, dt)
        assertEquals(listOf(0, 1), end.map { it.slot })
        assertTrue("the child is now on the right", end[0].body.shoulders.x > end[1].body.shoulders.x)
    }

    @Test
    fun twoFollowersOnOnePersonLeaveTheOtherPlayerLost() {
        val lock = PlayerLock(2)
        lock.update(emptyList(), listOf(person(0.7f), person(1.0f)), dt)
        val players = lock.update(listOf(person(0.72f), person(0.72f)), null, dt)
        assertEquals(listOf(0), players.map { it.slot })
        assertTrue(lock.searching)
    }

    @Test
    fun aLostPlayerIsFoundAgainNearWhereTheyWent() {
        val lock = PlayerLock(1)
        lock.update(emptyList(), listOf(person(0.5f)), dt)
        repeat(20) { lock.update(listOf(null), null, dt) }
        // Half a second later they turn up a step away, while a bigger stranger stands further off.
        val players = lock.update(listOf(null), listOf(person(0.75f), person(1.5f, size = 0.3f)), dt)
        assertEquals("near where they went, not the stranger", 0.75f, players.single().body.shoulders.x, 0.03f)
    }

    @Test
    fun aSecondPlayerJoinsBesideTheFirst() {
        val lock = PlayerLock(2)
        lock.update(emptyList(), listOf(person(0.6f)), dt)
        val players = lock.update(listOf(person(0.6f), null), listOf(person(0.6f), person(1.2f)), dt)
        assertEquals(listOf(0, 1), players.map { it.slot })
        assertTrue(!lock.searching)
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
    fun aFollowerSeesOnlyAroundItsPlayer() {
        val view = Framing.widest(4f / 3)
        val player = person(0.7f, size = 0.15f)
        val crop = view.follow(player, 4f / 3)
        val keep = view.keep(player, crop, 0.6f)
        fun inCrop(at: Vec2): Vec2 {
            val c = view.toCamera(at)
            return Vec2((c.x - crop.left) / crop.width, (c.y - crop.top) / crop.height)
        }
        val shoulders = inCrop(player.shoulders)
        assertTrue("the player is seen", shoulders.x in keep.left..keep.right && shoulders.y in keep.top..keep.bottom)
        // Someone two shoulder widths beside them is in the follower's square, but greyed out.
        val helper = inCrop(Vec2(0.7f + 0.15f * 2.2f, player.shoulders.y))
        assertTrue("the helper is in the square", helper.x in 0f..1f)
        assertTrue("the helper is hidden", helper.x !in keep.left..keep.right)
    }

    @Test
    fun blinkersGreyEverythingButWhatIsKept() {
        val width = 8
        val height = 6
        val pixels = java.nio.ByteBuffer.allocate(width * height * 4)
        repeat(width * height * 4) { pixels.put(it, 7) }
        Blinkers.cover(pixels, width, height, Box(0.25f, 0.5f, 0.75f, 1f))
        fun red(x: Int, y: Int) = pixels.get((y * width + x) * 4)
        assertEquals(7.toByte(), red(3, 4))
        assertEquals(0x80.toByte(), red(0, 4))
        assertEquals(0x80.toByte(), red(7, 5))
        assertEquals(0x80.toByte(), red(3, 0))
        assertEquals(0, pixels.position())
    }

    @Test
    fun theWholeViewIsSearchedInOverlappingSquares() {
        val view = Framing.widest(4f / 3)
        val squares = view.squares(4f / 3)
        assertEquals(3, squares.size)
        for (s in squares) assertEquals("square in pixels", s.height, s.width * 4f / 3, 0.001f)
        assertEquals(view.left, squares.first().left, 0.001f)
        assertEquals(view.left + view.width, squares.last().left + squares.last().width, 0.001f)
        squares.zipWithNext().forEach { (a, b) -> assertTrue("they overlap", b.left < a.left + a.width) }
    }

    @Test
    fun aFollowerLooksAroundItsPlayerOnly() {
        val view = Framing.widest(4f / 3)
        val body = person(0.6f, size = 0.15f)
        val crop = view.follow(body, 4f / 3)
        assertEquals("square in pixels", crop.height, crop.width * 4f / 3, 0.001f)
        val shoulders = crop.toStage(0.5f, 0.5f)
        val camera = view.toCamera(body.shoulders)
        assertTrue("the player is inside", camera.x in crop.left..crop.left + crop.width)
        assertTrue("the player is inside", camera.y in crop.top..crop.top + crop.height)
        assertTrue("much smaller than the picture", crop.width < 0.5f)
        assertTrue(shoulders.x.isFinite())
        assertTrue("inside the camera's picture", crop.left >= 0f && crop.left + crop.width <= 1.0001f)
    }

    @Test
    fun stageAndCameraPlacesConvertBothWays() {
        val view = Framing.around(4f / 3, headTops = listOf(0.3f), shoulderWidths = listOf(0.1f))
        val at = Vec2(0.4f, 0.6f)
        val back = view.toStage(view.toCamera(at).x, view.toCamera(at).y)
        assertEquals(at.x, back.x, 0.0001f)
        assertEquals(at.y, back.y, 0.0001f)
    }
}
