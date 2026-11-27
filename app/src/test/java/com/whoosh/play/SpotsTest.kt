package com.whoosh.play

import com.whoosh.game.Stage
import com.whoosh.ui.Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpotsTest {
    /** DESIGN.md: the outer 5 % holds nothing that matters; targets are 40 px (0.037) apart. */
    private val edge = 0.05f
    private val gap = 0.037f

    /** The hub's game cards are the largest choices in a row, and the book the largest above. */
    private val card = 0.14f
    private val book = 0.1f
    private val arrow = 0.085f

    @Test
    fun aFullRowFitsInsideThePictureAndApart() {
        val xs = Spots.row(4).map { Spots.at(it, Spots.LEVEL).x }
        assertTrue(xs.first() - card >= Stage.WIDTH * edge)
        assertTrue(xs.last() + card <= Stage.WIDTH * (1 - edge))
        xs.zipWithNext().forEach { (a, b) -> assertTrue("$a $b", b - a >= 2 * card + gap) }
    }

    @Test
    fun aShortRowStaysInTheMiddle() {
        assertEquals(listOf(0f), Spots.row(1))
        assertEquals(0f, Spots.row(2).sum(), 1e-6f)
        assertEquals(Spots.FOUR.toList(), Spots.row(4))
    }

    @Test
    fun twoAcrossStandApart() = assertTrue(2 * Spots.TWO >= 2 * Tokens.TARGET + gap)

    @Test
    fun aFullSizeTargetAboveTheHeadFitsAndClearsThoseBeside() {
        assertTrue(Spots.ABOVE - Tokens.TARGET >= edge)
        val apart = (Spots.at(0f, Spots.ABOVE) - Spots.at(Spots.TWO, Spots.LEVEL)).length
        assertTrue("$apart", apart >= 2 * Tokens.TARGET + gap)
    }

    @Test
    fun noChoiceStandsInTheLowerPartOfThePicture() {
        assertTrue(Spots.HIGH - book >= edge)
        assertTrue(Spots.LEVEL + card <= 0.6f)
    }

    @Test
    fun theBookAndThePageArrowStayClearOfEveryRowBelow() {
        val above = listOf(Spots.at(0f, Spots.HIGH) to book, Spots.at(Spots.BESIDE, Spots.HIGH) to arrow)
        for (count in 1..4) for (x in Spots.row(count)) for ((at, radius) in above) {
            val apart = (at - Spots.at(x, Spots.LEVEL)).length
            assertTrue("$count across: $apart", apart >= radius + card + gap)
        }
        assertTrue((above[0].first - above[1].first).length >= book + arrow + gap)
    }
}
