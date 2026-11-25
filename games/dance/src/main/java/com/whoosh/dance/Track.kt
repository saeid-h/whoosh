package com.whoosh.dance

import com.whoosh.game.Player
import com.whoosh.game.Vec2

/** Where one player's hands were lately, in shoulder widths from between the shoulders, by song time. */
class Track {
    private class Sample(val time: Float, val left: Vec2?, val right: Vec2?)

    private val samples = ArrayDeque<Sample>()

    fun add(time: Float, player: Player) {
        val middle = player.body.shoulders
        val k = 1 / player.body.scale
        // After a pause the song may go on a little earlier.
        while (samples.isNotEmpty() && samples.last().time >= time) samples.removeLast()
        samples += Sample(time, player.left?.let { (it.at - middle) * k }, player.right?.let { (it.at - middle) * k })
        while (samples.first().time < time - KEEP_S) samples.removeFirst()
    }

    fun step(from: Float, to: Float): Step {
        val a = at(from)
        val b = at(to)
        return Step.between(a?.left, a?.right, b?.left, b?.right)
    }

    /** How far the busier hand went. */
    fun travel(from: Float, to: Float): Float {
        val mine = samples.filter { it.time in from..to }
        return maxOf(length(mine.map { it.left }), length(mine.map { it.right }))
    }

    fun seen(from: Float, to: Float) = samples.any { it.time in from..to }

    private fun length(points: List<Vec2?>): Float {
        var sum = 0f
        var last: Vec2? = null
        for (p in points) {
            val before = last
            // Trembling is not dancing: only what leaves a small circle counts.
            if (p != null && (before == null || (p - before).length > TREMBLE)) {
                if (before != null) sum += (p - before).length
                last = p
            }
        }
        return sum
    }

    private fun at(time: Float): Sample? {
        val i = samples.indexOfLast { it.time <= time }
        if (i < 0) return null
        val a = samples[i]
        val b = samples.getOrNull(i + 1) ?: return a.takeIf { time - a.time < GAP_S }
        if (b.time - a.time > GAP_S) return null
        val k = (time - a.time) / (b.time - a.time)
        fun between(p: Vec2?, q: Vec2?) = if (p == null || q == null) null else p + (q - p) * k
        return Sample(time, between(a.left, b.left), between(a.right, b.right))
    }

    private companion object {
        /** A leader's four beats and the answer to them, at the slowest songs. */
        const val KEEP_S = 9f
        const val GAP_S = 0.3f
        const val TREMBLE = 0.2f
    }
}
