package com.whoosh.render

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class PictureMapTest {
    private fun map(rotation: Int, mirror: Boolean = false) =
        PictureMap.of(rotation, 0f, 0f, 1f, 1f, mirror)

    private fun same(x: Float, y: Float, got: FloatArray) =
        assertArrayEquals(floatArrayOf(x, y), got, 0.0001f)

    @Test
    fun uprightTopRightIsTheBuffersTopLeftAfterAQuarterTurnClockwise() {
        same(0f, 0f, map(90).apply(1f, 0f))
    }

    @Test
    fun quarterTurnsAreConsistent() {
        same(0f, 0f, map(0).apply(0f, 0f))
        same(0f, 0f, map(180).apply(1f, 1f))
        same(0f, 0f, map(270).apply(0f, 1f))
    }

    @Test
    fun mirrorSwapsLeftAndRightOnly() {
        same(1f, 0.25f, map(0, mirror = true).apply(0f, 0.25f))
        same(0f, 0.25f, map(0, mirror = true).apply(1f, 0.25f))
    }

    @Test
    fun cropPicksThePartAskedFor() {
        val crop = PictureMap.of(0, 0.1f, 0.2f, 0.5f, 0.6f, mirror = false)
        same(0.1f, 0.2f, crop.apply(0f, 0f))
        same(0.6f, 0.8f, crop.apply(1f, 1f))
    }
}
