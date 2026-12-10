package com.whoosh.play

import com.whoosh.game.Player
import com.whoosh.game.Vec2

/**
 * Where each player was last seen during a round, and whether they have been gone long enough to be
 * called back there. Tracking keeps a lost player's place for a while (ADR 0012); this shows where it is.
 */
class Absence(people: Int) {
    private val last = arrayOfNulls<Vec2>(people)
    private val gone = FloatArray(people)

    fun update(dt: Float, players: List<Player>) {
        for (i in last.indices) {
            val player = players.firstOrNull { it.slot == i }
            if (player != null) {
                last[i] = player.body.shoulders
                gone[i] = 0f
            } else {
                gone[i] += dt
            }
        }
    }

    /** Slots to call back, with where they stood; a blink of lost tracking is not worth a picture. */
    fun missing(): List<Pair<Int, Vec2>> =
        last.indices.mapNotNull { i -> last[i]?.takeIf { gone[i] > CALL_S }?.let { i to it } }

    private companion object {
        const val CALL_S = 0.6f
    }
}
