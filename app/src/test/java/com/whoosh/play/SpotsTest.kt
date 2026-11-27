package com.whoosh.play

import com.whoosh.game.Stage
import com.whoosh.ui.Tokens
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotsTest {
    /** DESIGN.md: the outer 5 % holds nothing that matters; targets are 40 px (0.037) apart. */
    private val edge = 0.05f
    private val gap = 0.037f

    /** The hub's game cards are the largest choices in a row, and the book the largest above. */
    private val card = 0.13f
    private val book = 0.1f

    private fun fits(row: FloatArray, radius: Float) {
        val xs = row.map { Spots.at(it, Spots.LEVEL).x }
        assertTrue(xs.first() - radius >= Stage.WIDTH * edge)
        assertTrue(xs.last() + radius <= Stage.WIDTH * (1 - edge))
        xs.zipWithNext().forEach { (a, b) -> assertTrue("$a $b", b - a >= 2 * radius + gap) }
    }

    @Test
    fun fourAcrossFitInsideThePictureAndApart() = fits(Spots.FOUR, Tokens.TARGET)

    @Test
    fun fiveAcrossFitInsideThePictureAndApart() = fits(Spots.FIVE, card)

    @Test
    fun twoAcrossStandApart() = assertTrue(2 * Spots.TWO >= 2 * Tokens.TARGET + gap)

    @Test
    fun noChoiceStandsInTheLowerPartOfThePicture() {
        // Above the head stand only smaller ones: the comic book at most.
        assertTrue(Spots.HIGH - book >= edge)
        assertTrue(Spots.LEVEL + card <= 0.6f)
        // The one above the head stays clear of the ones below it, also of a middle one.
        for (row in listOf(Spots.FOUR, Spots.FIVE)) for (x in row) {
            val apart = (Spots.at(0f, Spots.HIGH) - Spots.at(x, Spots.LEVEL)).length
            assertTrue("$apart", apart >= book + card + gap)
        }
    }
}
