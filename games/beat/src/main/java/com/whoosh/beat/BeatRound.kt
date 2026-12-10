package com.whoosh.beat

import com.whoosh.game.Hand
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Vec2
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** How exact a hit must be. Times in seconds, sizes in shoulder widths. */
data class Feel(val window: Float, val reach: Float, val mustArrive: Boolean, val hearts: Int, val minStars: Int) {
    companion object {
        fun of(level: Level) = when (level) {
            // A hand that waits on the pad counts: a five-year-old goes there early.
            Level.KID -> Feel(window = 0.25f, reach = 0.55f, mustArrive = false, hearts = 0, minStars = 1)
            Level.HERO -> Feel(window = 0.12f, reach = 0.45f, mustArrive = true, hearts = 3, minStars = 0)
        }
    }
}

sealed interface BeatEvent {
    data class Hit(val note: Note, val perfect: Boolean) : BeatEvent

    data class Missed(val note: Note) : BeatEvent

    data object LostHeart : BeatEvent

    data class Over(val stars: Int) : BeatEvent
}

/** Where a note is hit, and how near a hand must come. */
data class Target(val at: Vec2, val reach: Float)

/**
 * Judges hits. [update] is told the song time that the picture belongs to: when the player moved, less
 * the delay until they could hear and see the beat. No drawing, no sound.
 */
class BeatRound(val notes: List<Note>, private val end: Float, level: Level, people: Int) {
    private val feel = Feel.of(level)
    private val open = ArrayDeque(notes.sortedBy { it.time })
    private val inside = HashMap<Pair<Int, Side>, MutableMap<Spot, Float>>()
    private val onDrum = HashMap<Pair<Int, Side>, Float>()
    private var missesInRow = 0
    private var hits = 0

    /** Notes whose player was away: they count neither way. */
    private var away = 0

    val score = IntArray(people)
    var hearts = feel.hearts
        private set
    var over = false
        private set

    val colour: Float get() = if (notes.size <= away) 1f else hits.toFloat() / (notes.size - away)
    val pending: List<Note> get() = open

    fun update(time: Float, players: List<Player>): List<BeatEvent> {
        if (over) return emptyList()
        val events = mutableListOf<BeatEvent>()
        val drum = sharedDrum(players, feel.reach)
        for (player in players) for (hand in player.hands) follow(player, hand, drum, time)
        val here = players.map { it.slot }.toSet()
        for (note in open.toList()) {
            if (note.time - time > feel.window) break
            val off = time - note.time
            if (off > feel.window) {
                open.remove(note)
                // Someone who stepped out is not blamed.
                if (note.slot in here) miss(note, events) else away++
            } else if (hit(note, players, time)) {
                open.remove(note)
                hits++
                missesInRow = 0
                score[note.slot]++
                events += BeatEvent.Hit(note, abs(off) < feel.window / 2)
            }
        }
        if (time > end || open.isEmpty() || (feel.hearts > 0 && hearts <= 0)) {
            over = true
            events += BeatEvent.Over(max(STARS.count { colour >= it }, feel.minStars))
        }
        return events
    }

    /** Null while the note's player is away. */
    fun target(note: Note, players: List<Player>): Target? {
        if (note.shared) sharedDrum(players, feel.reach)?.let { return it }
        val player = players.firstOrNull { it.slot == note.slot } ?: return null
        return Target(place(player, note.spot), feel.reach * player.body.scale)
    }

    /** Remembers when each hand came onto each spot. */
    private fun follow(player: Player, hand: Hand, drum: Target?, time: Float) {
        val mine = inside.getOrPut(player.slot to hand.side) { HashMap() }
        for (spot in Spot.entries) {
            val at = place(player, spot)
            // Along the path: a fast hand passes a pad between two pictures.
            if (apart(at, hand.from, hand.at) <= feel.reach * player.body.scale) mine.getOrPut(spot) { time }
            else mine.remove(spot)
        }
        val key = player.slot to hand.side
        if (drum != null && apart(drum.at, hand.from, hand.at) <= drum.reach) onDrum.getOrPut(key) { time }
        else onDrum.remove(key)
    }

    private fun hit(note: Note, players: List<Player>, time: Float): Boolean {
        val player = players.firstOrNull { it.slot == note.slot } ?: return false
        val since = if (note.shared && players.size == 2) player.hands.mapNotNull { onDrum[note.slot to it.side] }
        else player.hands.filter { it.side == note.side }.mapNotNull { inside[note.slot to it.side]?.get(note.spot) }
        // Waiting on the pad counts from the beat on, so that it does not look like an early hit. The shared
        // drum can be so large that a hand comes from a pad within it.
        val mayWait = !feel.mustArrive || note.shared
        return since.any { it >= note.time - feel.window || (mayWait && time >= note.time) }
    }

    private fun miss(note: Note, events: MutableList<BeatEvent>) {
        events += BeatEvent.Missed(note)
        missesInRow++
        if (feel.hearts > 0 && missesInRow >= MISSES_PER_HEART) {
            missesInRow = 0
            hearts--
            events += BeatEvent.LostHeart
        }
    }

    companion object {
        val STARS = listOf(0.35f, 0.60f, 0.85f)
        private const val MISSES_PER_HEART = 4

        /** How far sideways a bent arm reaches, in shoulder widths from between the shoulders. */
        private const val ARM = 1.2f

        // Above the pause button, which the hands must not linger on, and below the score.
        private const val LOWEST = 0.84f
        private const val HIGHEST = 0.30f

        /** The drum between two players, as large as it takes for both to reach it without a step. */
        private fun sharedDrum(players: List<Player>, hitReach: Float): Target? {
            if (players.size != 2) return null
            val (a, b) = players.map { it.body.shoulders }
            val middle = (a + b) * 0.5f
            val reach = players.maxOf { p ->
                max(0f, abs(p.body.shoulders.x - middle.x) - ARM * p.body.scale) + hitReach * p.body.scale
            }
            return Target(Vec2(middle.x, min(middle.y, LOWEST - reach).coerceAtLeast(HIGHEST)), reach)
        }

        fun place(player: Player, spot: Spot): Vec2 = player.body.shoulders + spot.at * player.body.scale

        private fun apart(p: Vec2, a: Vec2, b: Vec2): Float {
            val way = b - a
            val long = way.x * way.x + way.y * way.y
            if (long < 1e-9f) return (p - a).length
            val t = (((p.x - a.x) * way.x + (p.y - a.y) * way.y) / long).coerceIn(0f, 1f)
            return (p - (a + way * t)).length
        }
    }
}
