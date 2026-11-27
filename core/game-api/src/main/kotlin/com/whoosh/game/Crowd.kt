package com.whoosh.game

/**
 * Who is playing now. Players come and go, a party most of all, and they stand wherever they like:
 * what belongs to a player follows where they stand, not their number.
 */
object Crowd {
    /**
     * Each present player's part of the stage, from left to right, split halfway between neighbours and
     * [edge] in from the sides. Players of slot [people] or above are not in the round.
     */
    fun zones(players: List<Player>, people: Int, edge: Float): Map<Int, Pair<Float, Float>> {
        val here = players.filter { it.slot < people }.sortedBy { it.body.shoulders.x }
        return here.mapIndexed { i, player ->
            val left = if (i == 0) 0f else (here[i - 1].body.shoulders.x + player.body.shoulders.x) / 2
            val right = if (i == here.lastIndex) Stage.WIDTH else (player.body.shoulders.x + here[i + 1].body.shoulders.x) / 2
            player.slot to (left + edge to right - edge)
        }.toMap()
    }

    /**
     * [x] moved inside [zone] far enough for something [radius] wide; the middle of the zone when it is
     * narrower than that, as it may be when a party stands close together.
     */
    fun fit(x: Float, zone: Pair<Float, Float>, radius: Float): Float {
        val (left, right) = zone
        return if (right - left < 2 * radius) (left + right) / 2 else x.coerceIn(left + radius, right - radius)
    }

    /** How many play now, never less than one: colour is shared among those present. */
    fun present(players: List<Player>, people: Int): Int = players.count { it.slot < people }.coerceAtLeast(1)
}
