package com.whoosh.play

import com.whoosh.audio.Line
import com.whoosh.game.Player
import com.whoosh.game.Vec2
import com.whoosh.ui.Hero
import com.whoosh.ui.Tokens

/** Each player in turn picks a hero. Little heroes copy the player; pointing at one tries it on. */
class PickHero(private val plan: Plan, private val slot: Int = 0) : Menu() {
    private var before = Hero.LION

    override fun enter(hand: Stagehand) {
        before = hand.progress.hero(slot)
        hand.setPeople(plan.people)
        hand.kit.voice.say(if (plan.people > 1 && slot == 0) Line.TURN_PHONE else Line.PICK_HERO, matters = true)
        super.enter(hand)
    }

    override fun who(players: List<Player>) = players.filter { it.slot == slot }

    override fun items(hand: Stagehand) = Hero.entries.mapIndexed { i, hero ->
        Item(Spots.at(Spots.FOUR[i], Spots.LEVEL), Tokens.TARGET, { h, at ->
            disc(h, at, Tokens.TARGET, if (hero == h.progress.hero(slot)) Tokens.GOOD else Tokens.PAINT[(i + 2) % 6])
            val body = latest?.body
            if (body != null) h.figure.draw(h.kit, hero, body, at - Vec2(0f, 0.005f), 0.15f)
        }, hero.suit, SIGNS[i]) { choose(it, hero) }
    }

    private companion object {
        /** On the phone remote, in the order of [Hero]. */
        val SIGNS = listOf("🦁", "🦉", "🤖", "🦕")
    }

    /** The hero this player had last time. */
    override fun default(hand: Stagehand) = before.ordinal

    override fun hovered(hand: Stagehand, index: Int?) {
        // The choice is tried on at once, so that seeing it needs no second step.
        hand.progress.setHero(slot, index?.let { Hero.entries[it] } ?: before)
    }

    private fun choose(hand: Stagehand, hero: Hero) {
        hand.progress.setHero(slot, hero)
        hand.kit.sounds.play(hero.call, 0.8f)
        hand.kit.voice.say(Line.valueOf(hero.name), matters = true)
        hand.go(if (slot + 1 < plan.people) PickHero(plan, slot + 1) else afterHeroes(plan))
    }

    override fun drawExtra(hand: Stagehand, players: List<Player>) {
        if (plan.people > 1 && players.isEmpty()) drawTurnPhone(hand, hand.now)
    }
}

/** Once everybody has a hero: a song if the game needs one, then stepping in. */
fun afterHeroes(plan: Plan): Screen =
    if (plan.game.needsSong && plan.song == null) PickSong(plan) else StepIn(plan)
