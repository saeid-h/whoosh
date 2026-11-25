package com.whoosh.fruit

import com.whoosh.game.Level

enum class Kind { APPLE, ORANGE, LEMON, KIWI, WATERMELON, POMEGRANATE, STAR, INK, GIANT }

/** Every number a play-test may want to change. Sizes and speeds of hands are in shoulder widths. */
data class Rules(
    val everySlow: Float,
    val everyFast: Float,
    val maxInAir: Int,
    val flight: Float,
    val hitSize: Float,
    val slashSpeed: Float,
    val target: Float,
    val inkChance: Float,
    val hearts: Int,
    val minStars: Int,
) {
    companion object {
        const val WAVES_S = 60f
        const val FINALE_S = 15f
        const val GIANT_HITS = 14
        const val GIANT_SHARE = 0.15f
        const val SUPER_S = 5f
        const val SUPER_REACH = 1.8f
        const val COMBO_S = 0.5f
        const val COMBO = 3
        const val HAND = 0.28f
        const val STAR_CHANCE = 0.05f
        const val BONUS_CHANCE = 0.08f
        val STARS = listOf(0.35f, 0.60f, 0.85f)

        fun of(level: Level) = when (level) {
            Level.KID -> Rules(
                everySlow = 1.2f, everyFast = 0.8f, maxInAir = 3, flight = 2.4f, hitSize = 1.35f,
                slashSpeed = 1.5f, target = 0.80f, inkChance = 0.06f, hearts = 0, minStars = 1,
            )
            Level.HERO -> Rules(
                everySlow = 0.7f, everyFast = 0.45f, maxInAir = 5, flight = 1.7f, hitSize = 1.1f,
                slashSpeed = 2.5f, target = 0.65f, inkChance = 0.14f, hearts = 3, minStars = 0,
            )
        }
    }
}
