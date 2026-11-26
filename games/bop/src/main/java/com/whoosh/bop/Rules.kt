package com.whoosh.bop

import com.whoosh.game.Level

/**
 * Where a balloon waits, in shoulder widths from between the shoulders, y down. Beside the body and
 * above it, never in front: the camera sees no depth, so a punch towards the TV cannot be told from
 * standing still.
 */
enum class Spot(val x: Float, val y: Float) {
    SIDE_LEFT(-1.55f, -0.05f),
    SIDE_RIGHT(1.55f, -0.05f),
    UP_LEFT(-0.95f, -1.3f),
    UP_RIGHT(0.95f, -1.3f),
    TOP(0f, -1.7f),
}

/** Every number a play-test may want to change. Sizes and speeds of hands are in shoulder widths. */
data class Rules(
    val everySlow: Float,
    val everyFast: Float,
    /** How long a balloon waits to be bopped before it floats away. */
    val life: Float,
    val hitSize: Float,
    val punchSpeed: Float,
    val target: Float,
    /** Balloons that may come at once; more than one is a one-two. */
    val most: Int,
    val dodgeEvery: Float,
    /** How long a ball shakes where it is before it comes. */
    val warn: Float,
    val dodgeFlight: Float,
    val hearts: Int,
    val minStars: Int,
) {
    /** A player on a late TV sees everything late: balloons wait longer and balls come slower. */
    fun forDelay(delayS: Float): Rules {
        val late = (delayS - PHONE_DELAY_S).coerceIn(0f, MOST_LATE_S)
        return copy(life = life + 2 * late, hitSize = hitSize * (1 + late), warn = warn + late, dodgeFlight = dodgeFlight + 2 * late)
    }

    companion object {
        const val PHONE_DELAY_S = 0.12f
        const val MOST_LATE_S = 0.3f
        const val WAVES_S = 60f
        const val FINALE_S = 15f
        const val GIANT_HITS = 12
        const val GIANT_SHARE = 0.15f
        const val DODGE_SHARE = 0.15f
        const val COMBO_S = 1f
        const val COMBO = 3

        /** A glove's reach around the hand. */
        const val GLOVE = 0.26f
        const val BALLOON = 0.42f
        const val BALL = 0.3f

        /** Around the nose; a little smaller than a head, so that a near miss is a dodge. */
        const val HEAD = 0.4f
        val STARS = listOf(0.35f, 0.60f, 0.85f)

        fun of(level: Level) = when (level) {
            Level.KID -> Rules(
                everySlow = 1.6f, everyFast = 1.1f, life = 3f, hitSize = 1.4f, punchSpeed = 1.2f, target = 0.8f,
                most = 2, dodgeEvery = 9f, warn = 1.4f, dodgeFlight = 2.6f, hearts = 0, minStars = 1,
            )
            Level.HERO -> Rules(
                everySlow = 1.1f, everyFast = 0.7f, life = 1.8f, hitSize = 1.1f, punchSpeed = 2f, target = 0.65f,
                most = 3, dodgeEvery = 5f, warn = 1f, dodgeFlight = 1.8f, hearts = 3, minStars = 0,
            )
        }
    }
}
