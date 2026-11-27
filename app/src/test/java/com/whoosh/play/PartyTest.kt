package com.whoosh.play

import com.whoosh.ui.Hero
import org.junit.Assert.assertEquals
import org.junit.Test

class PartyTest {
    @Test
    fun thePickedHeroesStayAndTheOthersDifferFromThem() {
        val dressed = partyHeroes(listOf(Hero.ROBOT, Hero.LION, Hero.ROBOT, Hero.TRICERATOPS))
        assertEquals(Hero.ROBOT, dressed[0])
        assertEquals(Hero.LION, dressed[1])
        assertEquals(4, dressed.toSet().size)
    }

    @Test
    fun twoWhoPickedTheSameHeroKeepItAndTheRestDiffer() {
        val dressed = partyHeroes(listOf(Hero.OWL, Hero.OWL, Hero.OWL, Hero.OWL))
        assertEquals(listOf(Hero.OWL, Hero.OWL), dressed.take(2))
        assertEquals(3, dressed.toSet().size)
    }

    @Test
    fun heroesThatDoNotRepeatAreLeftAlone() {
        val heroes = Hero.entries.toList()
        assertEquals(heroes, partyHeroes(heroes))
    }
}
