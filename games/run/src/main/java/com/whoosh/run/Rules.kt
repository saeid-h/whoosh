package com.whoosh.run

import com.whoosh.game.Level

/** Every number a play-test may want to change. Times are in seconds. */
data class Rules(
    /** How long a thing takes from the horizon to the runner's feet. */
    val approach: Float,
    val everySlow: Float,
    val everyFast: Float,
    /** How early and how late around its arrival a thing still counts. */
    val early: Float,
    val late: Float,
    /** Puddles across two lanes, which only one way past escapes. */
    val widePuddles: Boolean,
    val hearts: Int,
    val minStars: Int,
    /** How fast the finale's pot fills by itself, a share a second, for a child whose steps are not seen. */
    val sprintAlone: Float,
) {
    /** A player on a late TV sees everything late: things count later and for longer. */
    fun forDelay(delayS: Float): Rules {
        val behind = (delayS - PHONE_DELAY_S).coerceIn(0f, MOST_LATE_S)
        return copy(early = early - behind, late = late + 2 * behind)
    }

    companion object {
        const val PHONE_DELAY_S = 0.12f
        const val MOST_LATE_S = 0.3f
        const val RUN_S = 60f
        const val SPRINT_S = 12f

        /** Colour from things passed, drops caught, running in place and the finale's pot. */
        const val THINGS_SHARE = 0.6f
        const val DROPS_SHARE = 0.1f
        const val RUNNING_SHARE = 0.15f
        const val SPRINT_SHARE = 0.15f

        /** Steps a second that fill the pot in about six seconds. */
        const val SPRINT_CADENCE = 3f
        val STARS = listOf(0.35f, 0.60f, 0.85f)

        fun of(level: Level) = when (level) {
            Level.KID -> Rules(
                approach = 2.6f, everySlow = 2.6f, everyFast = 2f, early = 0.5f, late = 0.4f,
                widePuddles = false, hearts = 0, minStars = 1, sprintAlone = 0.06f,
            )
            Level.HERO -> Rules(
                approach = 1.8f, everySlow = 1.8f, everyFast = 1.2f, early = 0.3f, late = 0.25f,
                widePuddles = true, hearts = 3, minStars = 0, sprintAlone = 0f,
            )
        }
    }
}
