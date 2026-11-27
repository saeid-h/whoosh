package com.whoosh.play

import android.content.SharedPreferences
import com.whoosh.ui.Hero

/** The comic book: stars colour in one picture after another. */
object Book {
    const val PICTURES = 8
    const val STARS_EACH = 5
    const val STARS = PICTURES * STARS_EACH

    /** How much of a picture is coloured, 0 to 1. */
    fun colour(picture: Int, stars: Int): Float =
        ((stars - picture * STARS_EACH).toFloat() / STARS_EACH).coerceIn(0f, 1f)

    /** The picture being coloured; the last one when the book is full. */
    fun current(stars: Int): Int = (stars / STARS_EACH).coerceAtMost(PICTURES - 1)

    /** The picture that these new stars finished, if any. */
    fun finished(before: Int, after: Int): Int? =
        (after.coerceAtMost(STARS) / STARS_EACH).takeIf { it > before.coerceAtMost(STARS) / STARS_EACH }?.let { it - 1 }
}

/**
 * [heroes] by slot, with those after the first two changed where they repeat an earlier one: the first two
 * were picked, the others were not. Four heroes are enough for four players.
 */
fun partyHeroes(heroes: List<Hero>): List<Hero> {
    val out = heroes.toMutableList()
    for (slot in PICKED until out.size) {
        val taken = out.take(slot).toSet()
        if (out[slot] in taken) out[slot] = Hero.entries.firstOrNull { it !in taken } ?: out[slot]
    }
    return out
}

private const val PICKED = 2

/** What is remembered between sessions, on the phone only. With [pretend] players nothing is kept. */
class Progress(private val store: SharedPreferences, private val pretend: Boolean) {
    private var pretendStars = 0
    private val pretendHeroes = HashMap<Int, Hero>()

    val stars: Int get() = if (pretend) pretendStars else store.getInt(STARS, 0)

    /** Returns the stars there were before. */
    fun add(won: Int): Int {
        val before = stars
        if (pretend) pretendStars += won else store.edit().putInt(STARS, before + won).apply()
        return before
    }

    fun hero(slot: Int): Hero = pretendHeroes[slot] ?: Hero.entries.getOrNull(store.getInt(HERO + slot, slot)) ?: Hero.LION

    fun setHero(slot: Int, hero: Hero) {
        if (pretend) pretendHeroes[slot] = hero else store.edit().putInt(HERO + slot, hero.ordinal).apply()
    }

    /** Players 3 and 4 of a party, who pick no hero, get heroes the others do not wear. */
    fun dressParty(people: Int) {
        val dressed = partyHeroes(List(people) { hero(it) })
        dressed.forEachIndexed { slot, hero -> if (hero != hero(slot)) setHero(slot, hero) }
    }

    private companion object {
        const val STARS = "stars"
        const val HERO = "hero"
    }
}
