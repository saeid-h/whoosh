package com.whoosh.beat

import com.whoosh.audio.BeatMap
import com.whoosh.game.Level
import com.whoosh.game.Side
import com.whoosh.game.Vec2
import kotlin.random.Random

/** Where around the body a pad appears, in shoulder widths from between the shoulders. */
enum class Spot(val at: Vec2) {
    LEFT_HIGH(Vec2(-1.2f, -0.75f)), LEFT_MID(Vec2(-1.3f, 0.05f)), LEFT_LOW(Vec2(-1.0f, 0.8f)),
    RIGHT_HIGH(Vec2(1.2f, -0.75f)), RIGHT_MID(Vec2(1.3f, 0.05f)), RIGHT_LOW(Vec2(1.0f, 0.8f));

    val side: Side get() = if (ordinal < 3) Side.LEFT else Side.RIGHT
}

/**
 * One hit: a hand on a spot at a moment of the song. A boom is two notes at once. A shared note is a hit
 * on the drum between two players, with either hand; its spot is where it is while the other is away.
 */
data class Note(
    val id: Int, val time: Float, val slot: Int, val side: Side, val spot: Spot, val boom: Boolean,
    val shared: Boolean = false,
)

/** The part of a song that is played. */
data class Part(val from: Float, val to: Float)

object Patterns {
    const val LEAD_IN = 3f

    fun part(map: BeatMap, level: Level): Part {
        val first = map.beats.first()
        val last = map.beats.last()
        val length = if (level == Level.KID) 90f else 150f
        if (last - first <= length) return Part((first - 0.5f).coerceAtLeast(0f), last + 1f)
        // The loudest stretch is usually where a song is most fun.
        val start = map.beats.indices.filter { map.beats[it] + length <= last }.maxBy { i ->
            var sum = 0f
            var j = i
            while (j < map.beats.size && map.beats[j] < map.beats[i] + length) sum += map.loudness[j++]
            sum / (j - i)
        }
        return Part((map.beats[start] - 0.5f).coerceAtLeast(0f), map.beats[start] + length)
    }

    /**
     * Two players answer each other phrase by phrase. After both have had a turn they hit the drum between
     * them, and every fourth phrase they play together to a boom.
     */
    fun notes(map: BeatMap, part: Part, level: Level, people: Int, random: Random): List<Note> {
        val beats = map.beats.filter { it >= part.from + LEAD_IN && it <= part.to - 1.5f }
        if (beats.isEmpty()) return emptyList()
        val out = mutableListOf<Note>()
        var id = 0
        var hand = Side.LEFT
        val last = HashMap<Side, Spot>()
        val moments = moments(beats, map.period, level)
        moments.chunked(PHRASE).forEachIndexed { phrase, times ->
            val together = phrase % 4 == 3
            val slots = if (people == 1 || together) (0 until people).toList() else listOf(phrase % 2)
            val steps = times.mapIndexed { i, time ->
                val boom = together && i == times.lastIndex && times.size == PHRASE
                val spot = spot(hand, level, last[hand], random)
                val step = if (boom) listOf(Side.LEFT to Spot.LEFT_HIGH, Side.RIGHT to Spot.RIGHT_HIGH) else listOf(hand to spot)
                for ((side, where) in step) last[side] = where
                hand = if (hand == Side.LEFT) Side.RIGHT else Side.LEFT
                Triple(time, step, boom)
            }
            for ((i, beat) in steps.withIndex()) {
                val (time, step, boom) = beat
                if (people == 2 && phrase % 4 == 1 && i == PHRASE - 1) {
                    // Towards each other: player 0 stands on the left.
                    out += Note(id++, time, 0, Side.RIGHT, Spot.RIGHT_MID, boom = false, shared = true)
                    out += Note(id++, time, 1, Side.LEFT, Spot.LEFT_MID, boom = false, shared = true)
                    continue
                }
                for (slot in slots) for ((side, spot) in step) out += Note(id++, time, slot, side, spot, boom)
            }
        }
        return out
    }

    /** When hits fall: sparse at first, denser later, never closer than a player of this level can. */
    private fun moments(beats: List<Float>, period: Float, level: Level): List<Float> {
        val easy = if (level == Level.KID) 1.1f else 0.75f
        val hard = if (level == Level.KID) 0.85f else 0.42f
        val half = if (level == Level.HERO && period / 2 >= hard) {
            beats.zipWithNext().flatMap { (a, b) -> listOf(a, (a + b) / 2) } + beats.last()
        } else beats
        val out = mutableListOf<Float>()
        for (time in half) {
            val progress = (time - beats.first()) / (beats.last() - beats.first()).coerceAtLeast(1f)
            val gap = easy + (hard - easy) * progress
            // A little early is fine: the grid decides, not the gap.
            if (out.isEmpty() || time - out.last() >= gap - period * 0.1f) out += time
        }
        return out
    }

    private fun spot(hand: Side, level: Level, last: Spot?, random: Random): Spot {
        val cross = level == Level.HERO && random.nextFloat() < 0.18f
        val side = if (cross) (if (hand == Side.LEFT) Side.RIGHT else Side.LEFT) else hand
        val choices = Spot.entries.filter {
            // Crossing an arm is fine at chest height, not up or down on the far side.
            it.side == side && it != last && (!cross || it == Spot.LEFT_MID || it == Spot.RIGHT_MID)
        }
        return (choices.ifEmpty { Spot.entries.filter { it.side == hand } }).random(random)
    }

    private const val PHRASE = 4
}
