package com.whoosh.game

import kotlin.math.abs

/** Reports the sensor time at which a player's hands met. */
class ClapDetector {
    private var closing = false
    private var best = Float.MAX_VALUE
    private var bestTime = 0L

    /** The time of a clap that has just ended, or null. */
    fun update(player: Player?, timeNs: Long): Long? {
        val left = player?.left ?: return null
        val right = player.right ?: return null
        val apart = (left.at - right.at).length / player.body.scale
        if (!closing) {
            if (apart > OPEN) closing = true
            best = Float.MAX_VALUE
            return null
        }
        if (apart < best) {
            best = apart
            bestTime = timeNs
        }
        // Only the way back out shows which picture had the hands closest.
        if (best < MET && apart > best + BACK) {
            closing = false
            return bestTime
        }
        return null
    }

    private companion object {
        const val OPEN = 1.0f
        const val MET = 0.7f
        const val BACK = 0.12f
    }
}

/**
 * The whole delay a player lives with: from a beat leaving the phone, over the TV, the player and the
 * camera, until the clap is in a picture. People clap a little early, so this reads slightly low.
 */
class LagMeter(private val beatsNs: List<Long>) {
    data class Result(val delayMs: Int, val spreadMs: Int, val claps: Int)

    private val claps = mutableListOf<Long>()

    fun clap(timeNs: Long) {
        claps += timeNs
    }

    /** Null until enough claps agree. */
    fun result(): Result? {
        val late = beatsNs.mapNotNull { beat ->
            claps.map { (it - beat) / 1e6 }.filter { it in EARLY..LATE }.minByOrNull { abs(it - EXPECTED) }
        }
        if (late.size < ENOUGH) return null
        val middle = late.sorted()[late.size / 2]
        val spread = late.map { abs(it - middle) }.sorted()[late.size / 2]
        if (spread > MAX_SPREAD) return null
        return Result(middle.toInt(), spread.toInt(), late.size)
    }

    private companion object {
        const val EARLY = -150.0
        const val LATE = 750.0
        const val EXPECTED = 250.0
        const val ENOUGH = 6
        const val MAX_SPREAD = 90.0
    }
}
