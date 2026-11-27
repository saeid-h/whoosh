package com.whoosh.dance

import com.whoosh.game.Level
import com.whoosh.game.Player
import kotlin.math.max
import kotlin.random.Random

/**
 * How near to the wanted movement is near enough. Lateness in beats, [amount] as a share of its size,
 * [height] of the hands in shoulder widths.
 */
data class Feel(
    val early: Float, val late: Float, val amount: Float, val way: Float, val height: Float, val perMove: Int,
    val hearts: Int, val minStars: Int,
) {
    companion object {
        fun of(level: Level) = when (level) {
            // A five-year-old copies what they see and so is late: up to a whole beat is fine.
            Level.KID -> Feel(
                early = 0.3f, late = 1f, amount = 0.3f, way = 0.5f, height = 1.2f, perMove = 4, hearts = 0, minStars = 1,
            )
            Level.HERO -> Feel(
                early = 0.3f, late = 0.45f, amount = 0.45f, way = 0.7f, height = 0.8f, perMove = 2, hearts = 3, minStars = 0,
            )
        }
    }
}

enum class Section(val share: Float, val seconds: Float) {
    WARM_UP(0.10f, 15f), COPY(0.40f, 40f), TOGETHER(0.35f, 25f), FINALE(0.15f, 10f);

    val free get() = this == WARM_UP || this == FINALE
}

enum class Doing { FREE, WATCH, ANSWER, TOGETHER }

/**
 * One beat of the dance. [move] is null while a player leads. [from] is the beat a leader's movement is
 * taken from, [into] how many beats the move is old.
 */
data class Beat(
    val time: Float, val until: Float, val part: Section, val doing: Doing, val move: Move?, val into: Int,
    val leader: Int?, val from: Int?,
)

sealed interface DanceEvent {
    /** [good] counts good beats of this player in a row. */
    data class Good(val slot: Int, val good: Int, val free: Boolean) : DanceEvent

    data class Missed(val slot: Int) : DanceEvent

    data object LostHeart : DanceEvent

    data class Over(val stars: Int) : DanceEvent
}

/** What is danced on which beat of the song. */
object Dance {
    const val LENGTH_S = 93f
    const val LEAD_IN = 2f
    private const val BAR = 4

    fun plan(songBeats: List<Float>, level: Level, people: Int, random: Random): List<Beat> {
        if (songBeats.size < 2) return emptyList()
        val moves = Moves(level, random)
        val out = mutableListOf<Beat>()
        val span = songBeats.last() - songBeats.first()
        val whole = Section.entries.sumOf { it.seconds.toDouble() }.toFloat()
        var end = 0f
        for (part in Section.entries) {
            end += part.seconds
            var bar = 0
            // Whole bars, and in the copying part whole turns of showing and answering.
            val unit = if (part == Section.COPY) BAR * 2 else BAR
            while (out.size + unit < songBeats.size && songBeats[out.size] - songBeats.first() < span * end / whole - 1e-3) {
                addBars(out, songBeats, part, bar++, unit, level, people, moves)
            }
        }
        return out
    }

    private fun addBars(
        out: MutableList<Beat>, beats: List<Float>, part: Section, bar: Int, unit: Int, level: Level, people: Int,
        moves: Moves,
    ) {
        val perMove = Feel.of(level).perMove
        // Two players: the hero shows twice, then each of them leads once.
        val leader = if (part == Section.COPY && people == 2 && bar % 4 >= 2) bar % 2 else null
        val chosen = List(BAR / perMove) { if (leader == null) moves.next() else null }
        val start = out.size
        repeat(unit) { i ->
            val inBar = i % BAR
            val doing = when {
                part.free -> Doing.FREE
                part == Section.TOGETHER -> Doing.TOGETHER
                i < BAR -> Doing.WATCH
                else -> Doing.ANSWER
            }
            val at = start + i
            out += Beat(
                beats[at], beats[at + 1], part, doing, chosen[inBar / perMove], inBar % perMove, leader,
                if (leader != null && doing == Doing.ANSWER) at - BAR else null,
            )
        }
    }

    /** Never the same move twice in a row, and every move before one comes again. */
    private class Moves(level: Level, private val random: Random) {
        private val all = Move.of(level)
        private val bag = mutableListOf<Move>()
        private var last: Move? = null

        fun next(): Move {
            if (bag.isEmpty()) {
                bag += all.shuffled(random)
                if (bag.first() == last) bag += bag.removeAt(0)
            }
            return bag.removeAt(0).also { last = it }
        }
    }
}

/** Judges the dancing. [update] is told the song time that the picture belongs to. No drawing, no sound. */
class DanceRound(val beats: List<Beat>, level: Level, private val people: Int) {
    private val feel = Feel.of(level)
    private val tracks = List(people) { Track() }
    private val row = IntArray(people)
    private var judged = 0
    private var bad = 0
    private var won = 0f

    val score = IntArray(people)
    var hearts = feel.hearts
        private set
    var over = false
        private set

    val colour: Float get() = won.coerceIn(0f, 1f)

    /** What a good beat is worth, so that each part gives its share. */
    private val worth = Section.entries.associateWith { part ->
        val count = beats.filter { it.part == part }.sumOf { dancers(it).size }
        if (count == 0) 0f else part.share / count
    }.let { plain ->
        val whole = beats.sumOf { b -> dancers(b).size * plain.getValue(b.part).toDouble() }.toFloat()
        plain.mapValues { if (whole == 0f) 0f else it.value / whole }
    }

    /** Who is judged on a beat. Watching is not; showing a move to the other player is. */
    fun dancers(beat: Beat): List<Int> = when {
        beat.doing == Doing.WATCH -> listOfNotNull(beat.leader)
        beat.doing == Doing.ANSWER && beat.leader != null -> (0 until people).filter { it != beat.leader }
        else -> (0 until people).toList()
    }

    fun update(time: Float, players: List<Player>): List<DanceEvent> {
        if (over) return emptyList()
        val events = mutableListOf<DanceEvent>()
        for (player in players) if (player.slot < people) tracks[player.slot].add(time, player)
        while (judged < beats.size && time >= due(beats[judged])) {
            val beat = beats[judged++]
            val dancing = dancers(beat)
            // A beat's colour is shared among the dancers there, so that it does not matter how many come and go.
            val seen = dancing.count { tracks[it].seen(beat.time, due(beat)) }
            val share = if (seen == 0) 1f else dancing.size.toFloat() / seen
            for (slot in dancing) judge(beat, slot, share, events)
        }
        if (judged >= beats.size || (feel.hearts > 0 && hearts <= 0)) {
            over = true
            events += DanceEvent.Over(max(STARS.count { colour >= it }, feel.minStars))
        }
        return events
    }

    private fun period(beat: Beat) = beat.until - beat.time

    private fun due(beat: Beat) = beat.until + feel.late * period(beat)

    private fun judge(beat: Beat, slot: Int, share: Float, events: MutableList<DanceEvent>) {
        val track = tracks[slot]
        // Someone who stepped out is not blamed.
        if (!track.seen(beat.time, due(beat))) return
        if (good(beat, track)) {
            won += worth.getValue(beat.part) * share
            score[slot]++
            row[slot]++
            bad = 0
            events += DanceEvent.Good(slot, row[slot], beat.part.free)
            return
        }
        row[slot] = 0
        events += DanceEvent.Missed(slot)
        // Dancing freely cannot go wrong, and neither can making up a move.
        if (beat.part.free || beat.leader == slot) return
        if (feel.hearts > 0 && ++bad >= MISSES_PER_HEART) {
            bad = 0
            hearts--
            events += DanceEvent.LostHeart
        }
    }

    private fun good(beat: Beat, track: Track): Boolean {
        val p = period(beat)
        val moved = track.travel(beat.time, beat.until + (feel.late * p) / 2) >= FREE_TRAVEL
        if (beat.part.free || (beat.leader != null && beat.doing == Doing.WATCH)) return moved
        val wanted = wanted(beat) ?: return moved
        var shift = -feel.early
        var any = false
        while (shift <= feel.late + 1e-3f) {
            val match = track.step(beat.time + shift * p, beat.until + shift * p).against(wanted, LEAST)
            if (match != null && match.size >= feel.amount && match.way >= feel.way && match.off <= feel.height) any = true
            shift += SHIFT
        }
        return any
    }

    /** Null when a leader hardly moved; then any movement is an answer. */
    private fun wanted(beat: Beat): Step? {
        val move = beat.move
        if (move != null) {
            val a = move.at(beat.into.toFloat())
            val b = move.at(beat.into + 1f)
            return Step.between(a.left, a.right, b.left, b.right)
        }
        val shown = beats[beat.from ?: return null]
        val step = tracks[checkNotNull(beat.leader)].step(shown.time, shown.until)
        return step.takeIf { (it.left?.length ?: 0f) + (it.right?.length ?: 0f) > LEAST }
    }

    companion object {
        val STARS = listOf(0.35f, 0.60f, 0.85f)
        private const val MISSES_PER_HEART = 4
        private const val SHIFT = 0.1f

        /** In shoulder widths. */
        private const val LEAST = 0.4f
        private const val FREE_TRAVEL = 0.35f
    }
}
