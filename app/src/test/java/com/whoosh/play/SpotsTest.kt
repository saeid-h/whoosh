package com.whoosh.play

import com.whoosh.game.Stage
import com.whoosh.ui.Tokens
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotsTest {
    /** DESIGN.md: the outer 5 % holds nothing that matters; targets are 40 px (0.037) apart. */
    private val edge = 0.05f
    private val gap = 0.037f

    /** The hub's game cards are the largest choices in a row. */
    private val card = 0.14f
    private val book = 0.11f

    @Test
    fun fourAcrossFitInsideThePictureAndApart() {
        val xs = Spots.FOUR.map { Spots.at(it, Spots.LEVEL).x }
        assertTrue(xs.first() - card >= Stage.WIDTH * edge)
        assertTrue(xs.last() + card <= Stage.WIDTH * (1 - edge))
        xs.zipWithNext().forEach { (a, b) -> assertTrue("$a $b", b - a >= 2 * card + gap) }
    }

    @Test
    fun twoAcrossStandApart() = assertTrue(2 * Spots.TWO >= 2 * Tokens.TARGET + gap)

    @Test
    fun noChoiceStandsInTheLowerPartOfThePicture() {
        // Above the head stand only smaller ones: the comic book at most.
        assertTrue(Spots.HIGH - book >= edge)
        assertTrue(Spots.LEVEL + card <= 0.6f)
        // The one above the head stays clear of the inner ones below it.
        val apart = (Spots.at(0f, Spots.HIGH) - Spots.at(Spots.FOUR[1], Spots.LEVEL)).length
        assertTrue("$apart", apart >= book + card + gap)
    }
}
