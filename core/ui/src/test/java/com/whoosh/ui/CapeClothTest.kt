package com.whoosh.ui

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CapeClothTest {
    private val size = 0.2f

    private fun body(x: Float, y: Float = 0.4f, swapped: Boolean = false): Body {
        val points = MutableList(Joint.COUNT) { Point(Vec2(x, y), 1f) }
        val side = if (swapped) -size / 2 else size / 2
        points[Joint.LEFT_SHOULDER] = Point(Vec2(x - side, y), 1f)
        points[Joint.RIGHT_SHOULDER] = Point(Vec2(x + side, y), 1f)
        return Body(points)
    }

    private fun CapeCloth.run(seconds: Float, at: (Float) -> Body): CapeCloth {
        repeat((seconds * 60).toInt()) { update(at(it / 60f), 1 / 60f, it / 60f) }
        return this
    }

    private fun longest(cloth: CapeCloth) =
        (cloth.left.zipWithNext() + cloth.right.zipWithNext()).maxOf { (a, b) -> (b - a).length }

    @Test
    fun hangsBelowTheShouldersAndWiderThanThem() {
        val cloth = CapeCloth().run(2f) { body(0.9f) }
        assertTrue(cloth.left.last().y > 0.4f + size * 1.5f)
        assertTrue(cloth.left.last().x < 0.9f - size)
        assertTrue(cloth.right.last().x > 0.9f + size)
        assertEquals(0.9f, (cloth.left.last().x + cloth.right.last().x) / 2, size * 0.1f)
    }

    @Test
    fun trailsBehindAMovingPlayerAndCatchesUp() {
        val moving = CapeCloth().run(1f) { t -> body(0.4f + t * 0.8f) }
        val middle = (moving.left.last().x + moving.right.last().x) / 2
        val shoulders = (moving.left.first().x + moving.right.first().x) / 2
        assertTrue("$middle behind $shoulders", middle < shoulders - size * 0.3f)
        moving.run(2f) { body(1.2f) }
        assertEquals(1.2f, (moving.left.last().x + moving.right.last().x) / 2, size * 0.1f)
    }

    @Test
    fun staysWholeWhenThePlayerJumpsOrThePictureStalls() {
        val cloth = CapeCloth().run(1f) { body(0.4f) }
        val still = longest(cloth)
        cloth.update(body(1.5f, 0.2f), 0f, 1f)
        assertTrue(longest(cloth) < still * 1.3f)
        cloth.update(body(0.3f, 0.6f), 0.05f, 1f)
        assertTrue(longest(cloth) < still * 1.3f)
        assertTrue((cloth.left + cloth.right).all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun theSidesDoNotCrossWhenThePlayerTurnsRound() {
        val cloth = CapeCloth().run(1f) { body(0.9f, swapped = it > 0.5f) }
        cloth.left.zip(cloth.right).forEach { (l, r) -> assertTrue(l.x < r.x) }
    }
}
