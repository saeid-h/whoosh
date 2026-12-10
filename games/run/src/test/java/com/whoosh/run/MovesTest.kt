package com.whoosh.run

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MovesTest {
    private val dt = 1f / 30

    /** Standing still for a moment, so that how they stand is known. */
    private fun standing(x: Float = 0.8f, size: Float = 0.2f) =
        Moves().apply { repeat(30) { update(runner(x, size = size), dt) } }

    @Test
    fun standingStillIsNothing() {
        val pose = standing().update(runner(0.8f), dt)
        assertEquals(Pose(jumping = false, ducking = false, lane = Lane.MIDDLE, running = false), pose)
    }

    @Test
    fun aSmallHopIsAJumpForAChildAndAParentAlike() {
        for (size in listOf(0.12f, 0.24f)) {
            val moves = standing(size = size)
            assertTrue("size $size", moves.update(runner(0.8f, size = size, up = 0.5f), dt).jumping)
        }
    }

    @Test
    fun bobbingWhileRunningIsNotAJump() =
        assertFalse(standing().update(runner(0.8f, up = 0.15f), dt).jumping)

    @Test
    fun crouchingIsADuck() {
        val pose = standing().update(runner(0.8f, down = 1f), dt)
        assertTrue(pose.ducking)
        assertFalse(pose.jumping)
    }

    @Test
    fun aStepAsideChangesLaneAndAWobbleDoesNot() {
        val moves = standing()
        assertEquals(Lane.MIDDLE, moves.update(runner(0.8f + 0.15f), dt).lane)
        assertEquals(Lane.RIGHT, moves.update(runner(0.8f + 0.25f), dt).lane)
        // Back a little, still in the lane: it does not flicker at its edge.
        assertEquals(Lane.RIGHT, moves.update(runner(0.8f + 0.17f), dt).lane)
        assertEquals(Lane.MIDDLE, moves.update(runner(0.8f + 0.05f), dt).lane)
        assertEquals(Lane.LEFT, moves.update(runner(0.8f - 0.25f), dt).lane)
    }

    @Test
    fun kneesTakingTurnsIsRunning() {
        val moves = standing()
        var pose = moves.update(runner(0.8f), dt)
        // Three steps a second.
        repeat(30) { i -> pose = moves.update(runner(0.8f, knee = if ((i / 5) % 2 == 0) 0.4f else -0.4f), dt) }
        assertTrue(pose.running)
        assertTrue(moves.cadence >= 2f)
        repeat(40) { pose = moves.update(runner(0.8f), dt) }
        assertFalse(pose.running)
    }

    @Test
    fun aRunnerWhoDriftsIsNotLeftInALane() {
        val moves = standing()
        // They slowly end up a lane's width to the right and stay there.
        repeat(600) { i -> moves.update(runner(0.8f + 0.25f * minOf(1f, i / 300f)), dt) }
        assertEquals(Lane.MIDDLE, moves.update(runner(1.05f), dt).lane)
    }
}
