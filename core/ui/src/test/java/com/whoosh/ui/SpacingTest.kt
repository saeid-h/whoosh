package com.whoosh.ui

import com.whoosh.game.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpacingTest {
    /** Marks made by a hand going one unit to the right in so many pictures. */
    private fun marks(pictures: Int): List<Float> {
        val spacing = Spacing(0.5f)
        return (0..pictures).flatMap { spacing.along(Vec2(it / pictures.toFloat(), 0.3f), 0.2f) }.map { it.first.x }
    }

    @Test
    fun marksDoNotDependOnHowManyPicturesThereAre() {
        val expected = (1..9).map { it * 0.1f }
        for (pictures in listOf(2, 7, 40, 100)) {
            val made = marks(pictures)
            assertTrue("$pictures: $made", made.size in 9..10)
            expected.zip(made).forEach { (a, b) -> assertEquals(a, b, 0.002f) }
        }
    }

    @Test
    fun aStillOrTremblingHandLeavesNothing() {
        val spacing = Spacing(0.5f)
        assertTrue((0..200).all { spacing.along(Vec2(0.5f + (it % 3) * 0.02f, 0.5f), 0.2f).isEmpty() })
    }

    @Test
    fun aHandFoundAgainElsewhereDidNotTravelThere() {
        val spacing = Spacing(0.5f)
        spacing.along(Vec2(0f, 0f), 0.1f)
        spacing.along(null, 0.1f)
        assertTrue(spacing.along(Vec2(1f, 0f), 0.1f).isEmpty())
        assertTrue(spacing.along(Vec2(0f, 0f), 0.1f).isEmpty())
        assertEquals(0, spacing.count)
    }
}
