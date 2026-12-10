package com.whoosh.freeze

import com.whoosh.game.Crowd
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Vec2
import kotlin.math.max
import kotlin.random.Random

/** Every number a play-test may want to change. Times are in seconds, angles in degrees. */
data class Feel(
    val freezes: Int,
    val danceShortest: Float,
    val danceLongest: Float,
    /** How long a freeze waits for everybody to strike the pose. */
    val window: Float,
    val tolerance: Float,
    val judgeLean: Boolean,
    val hearts: Int,
    val minStars: Int,
) {
    companion object {
        fun of(level: Level) = when (level) {
            Level.KID -> Feel(
                freezes = 7, danceShortest = 5f, danceLongest = 8f, window = 5f, tolerance = 40f,
                judgeLean = false, hearts = 0, minStars = 1,
            )
            Level.HERO -> Feel(
                freezes = 9, danceShortest = 4f, danceLongest = 7f, window = 3f, tolerance = 28f,
                judgeLean = true, hearts = 3, minStars = 0,
            )
        }
    }
}

sealed interface Happening {
    /** The music stops and the hero strikes [pose]. */
    data class Freeze(val pose: Pose) : Happening

    /** [quick] is how much of the window was left, 0 to 1. */
    data class Frozen(val slot: Int, val quick: Float) : Happening

    data class TooLate(val slot: Int, val costsHeart: Boolean) : Happening

    /** The music goes on. */
    data object Dance : Happening

    data class Over(val stars: Int) : Happening
}

/**
 * One round of freeze dance: dance while the music plays; when it stops, strike the hero's pose. It counts
 * the moment it is struck: nobody is asked to hold still (ADR 0015).
 */
class FreezeRound(level: Level, private val people: Int, private val random: Random) {
    val feel = Feel.of(level)
    private val likeness = Likeness(feel.tolerance, feel.judgeLean)
    private val poses = Shape.of(level)

    /** How long each stretch of dancing before a freeze lasts; the song must last as long. */
    val dances: List<Float> = List(feel.freezes) { i ->
        if (i == 0) FIRST_S else feel.danceShortest + random.nextFloat() * (feel.danceLongest - feel.danceShortest)
    }
    val danceSeconds: Float get() = dances.sum()

    private val events = mutableListOf<Happening>()
    private val struck = FloatArray(people)
    private val last = arrayOfNulls<Pair<Vec2, Vec2>>(people)
    private val travel = FloatArray(people)
    private val sampled = FloatArray(people)
    private val seenInFreeze = BooleanArray(people)
    private var won = 0f
    private var danced = 0f
    private var done = 0
    private var left = dances[0]

    val score = IntArray(people)
    val frozen = BooleanArray(people)
    var freezing = false
        private set
    var pose: Pose? = null
        private set
    var hearts = feel.hearts
        private set
    var over = false
        private set

    val colour: Float get() = (won + danced).coerceIn(0f, 1f)

    /** How much of the freeze's window is left, 0 to 1. */
    val window: Float get() = if (freezing) (left / feel.window).coerceIn(0f, 1f) else 0f

    /** Freezes still to come, as a share of all. */
    val toCome: Float get() = 1f - done.toFloat() / feel.freezes

    fun update(dt: Float, players: List<Player>): List<Happening> {
        events.clear()
        if (over) return emptyList()
        left -= dt
        val here = players.filter { it.slot < people }
        if (freezing) freeze(dt, here) else dance(dt, here)
        return events.toList()
    }

    /** Dancing is anything that moves the hands; it brings some colour and cannot go wrong. */
    private fun dance(dt: Float, players: List<Player>) {
        for (player in players) {
            val slot = player.slot
            val body = player.body
            val hands = (body[Joint.LEFT_WRIST].at - body.shoulders) * (1 / body.scale) to
                (body[Joint.RIGHT_WRIST].at - body.shoulders) * (1 / body.scale)
            last[slot]?.let { (l, r) -> travel[slot] += (hands.first - l).length + (hands.second - r).length }
            last[slot] = hands
            sampled[slot] += dt
            if (sampled[slot] >= SAMPLE_S) {
                if (travel[slot] >= MOVING * SAMPLE_S) {
                    val here = Crowd.present(players, people)
                    danced = (danced + DANCE_SHARE * SAMPLE_S / (danceSeconds * DANCING_PART * here)).coerceAtMost(DANCE_SHARE)
                }
                travel[slot] = 0f
                sampled[slot] = 0f
            }
        }
        if (left <= 0f) startFreeze()
    }

    private fun startFreeze() {
        val before = pose
        // Never the same pose twice in a row.
        val next = poses.filter { it != before }.let { it[random.nextInt(it.size)] }
        pose = next
        freezing = true
        left = feel.window
        frozen.fill(false)
        struck.fill(0f)
        seenInFreeze.fill(false)
        events += Happening.Freeze(next)
    }

    private fun freeze(dt: Float, players: List<Player>) {
        val wanted = checkNotNull(pose)
        for (player in players) {
            val slot = player.slot
            seenInFreeze[slot] = true
            if (frozen[slot]) continue
            // A pose passed through on the way to another does not count: it must be there a moment.
            struck[slot] = if (likeness.matches(player.body, wanted)) struck[slot] + dt else 0f
            if (struck[slot] < STRUCK_S) continue
            frozen[slot] = true
            score[slot]++
            events += Happening.Frozen(slot, window)
        }
        val waiting = (0 until people).filter { seenInFreeze[it] && !frozen[it] }
        val anyone = seenInFreeze.any { it }
        if (left > 0f && (waiting.isNotEmpty() || !anyone)) return
        // Shared among everyone in this freeze, so that it does not matter how many come and go.
        if (anyone) won += FREEZE_SHARE / feel.freezes * frozen.count { it } / seenInFreeze.count { it }
        // Someone who stepped out is not blamed.
        for (slot in waiting) {
            val costs = feel.hearts > 0
            if (costs) hearts--
            events += Happening.TooLate(slot, costs)
        }
        endFreeze()
    }

    private fun endFreeze() {
        freezing = false
        done++
        last.fill(null)
        if (done >= feel.freezes || (feel.hearts > 0 && hearts <= 0)) return finish()
        left = dances[done]
        events += Happening.Dance
    }

    private fun finish() {
        over = true
        events += Happening.Over(max(STARS.count { colour >= it }, feel.minStars))
    }

    companion object {
        val STARS = listOf(0.35f, 0.60f, 0.85f)
        const val FREEZE_SHARE = 0.75f
        const val DANCE_SHARE = 0.25f
        private const val FIRST_S = 4f

        /** Struck for this long counts; short enough not to feel like holding still. */
        const val STRUCK_S = 0.2f
        private const val SAMPLE_S = 0.5f

        /** Shoulder widths a second that both hands together travel when dancing. */
        private const val MOVING = 1.2f

        /** Dancing this much of the time earns all of dancing's colour. */
        private const val DANCING_PART = 0.6f
    }
}
