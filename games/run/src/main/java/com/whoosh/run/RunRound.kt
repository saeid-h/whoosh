package com.whoosh.run

import com.whoosh.game.Crowd
import com.whoosh.game.Level
import com.whoosh.game.Player
import kotlin.math.max
import kotlin.random.Random

/** What comes down a path: jumped over, ducked under, stepped round, or caught. */
enum class Kind { HURDLE, BAR, PUDDLE, DROP }

/**
 * Something on runner [slot]'s path, reaching their feet at [arrives] seconds into the round. [lanes]
 * is where a puddle lies or a drop floats; a hurdle and a bar fill the path.
 */
class Thing(val id: Int, val slot: Int, val kind: Kind, val lanes: Set<Lane>, val arrives: Float)

sealed interface Happening {
    data class Appeared(val what: Thing) : Happening

    data class Passed(val what: Thing) : Happening

    data class Missed(val what: Thing, val costsHeart: Boolean) : Happening

    data object Sprint : Happening

    data object Filled : Happening

    data class Over(val stars: Int) : Happening
}

/** One round: what comes down each path, what was passed, and how much colour is back. */
class RunRound(level: Level, private val people: Int, private val random: Random, delayS: Float = 0f) {
    val rules = Rules.of(level).forDelay(delayS)
    private val meanEvery = (rules.everySlow + rules.everyFast) / 2
    // For one runner; what each thing brings is shared among the runners [here] at the time.
    private val quota = (Rules.RUN_S - FIRST_S) / meanEvery
    private val dropQuota = (Rules.RUN_S - FIRST_S) / DROP_EVERY_S
    private var here = 1

    private val moves = List(people) { Moves() }
    private val wait = FloatArray(people) { FIRST_S + it * 0.5f }
    private val dropWait = FloatArray(people) { FIRST_S + DROP_EVERY_S / 2 }
    private val events = mutableListOf<Happening>()
    private var ids = 0
    private var won = 0f

    val things = mutableListOf<Thing>()
    val poses = arrayOfNulls<Pose>(people)
    val score = IntArray(people)
    var time = 0f
        private set
    var hearts = rules.hearts
        private set
    var over = false
        private set

    /** The finale's paint pot, 0 to 1. */
    var pot = 0f
        private set

    val sprinting: Boolean get() = time >= Rules.RUN_S
    val timeLeft: Float get() = max(0f, Rules.RUN_S + Rules.SPRINT_S - time)
    val colour: Float get() = (won + Rules.SPRINT_SHARE * pot).coerceIn(0f, 1f)

    /** Where runner [slot] stood, for drawing their path; null before they were first seen. */
    fun moves(slot: Int): Moves? = moves[slot].takeIf { !it.size.isNaN() }

    fun update(dt: Float, players: List<Player>): List<Happening> {
        events.clear()
        if (over) return emptyList()
        val wasSprinting = sprinting
        time += dt
        poses.fill(null)
        for (player in players) if (player.slot < people) poses[player.slot] = moves[player.slot].update(player.body, dt)
        here = Crowd.present(players, people)
        if (sprinting && !wasSprinting) startSprint()
        if (sprinting) fill(dt) else {
            spawn(dt)
            running(dt)
        }
        judge()
        if (pot >= 1f || timeLeft <= 0f || (rules.hearts > 0 && hearts <= 0)) finish()
        return events.toList()
    }

    private fun spawn(dt: Float) {
        for (slot in 0 until people) {
            val pose = poses[slot] ?: continue
            wait[slot] -= dt
            dropWait[slot] -= dt
            val arrives = time + rules.approach
            // Two things at a runner's feet at once could not both be passed: a drop in a puddle's lane
            // would lead into it.
            if (things.any { it.slot == slot && it.arrives > arrives - MIN_GAP_S }) continue
            if (wait[slot] <= 0f) {
                wait[slot] = rules.everySlow + (rules.everyFast - rules.everySlow) * time / Rules.RUN_S
                add(Thing(ids++, slot, kind(), puddle(pose.lane), arrives))
            } else if (dropWait[slot] <= 0f) {
                dropWait[slot] = DROP_EVERY_S
                add(Thing(ids++, slot, Kind.DROP, setOf(dropLane(pose.lane)), arrives))
            }
        }
    }

    private fun add(thing: Thing) {
        things += thing
        events += Happening.Appeared(thing)
    }

    private fun kind(): Kind {
        val roll = random.nextFloat()
        return when {
            roll < 0.35f -> Kind.HURDLE
            roll < 0.65f -> Kind.BAR
            else -> Kind.PUDDLE
        }
    }

    /** Where the runner is now, so that a puddle makes them move; in Hero sometimes a lane more. */
    private fun puddle(now: Lane): Set<Lane> {
        if (!rules.widePuddles || random.nextBoolean()) return setOf(now)
        val beside = Lane.entries.filter { kotlin.math.abs(it.offset - now.offset) == 1 }
        return setOf(now, beside[random.nextInt(beside.size)])
    }

    /** Half the drops float in another lane, to step over to. */
    private fun dropLane(now: Lane): Lane {
        if (random.nextBoolean()) return now
        val other = Lane.entries.filter { it != now }
        return other[random.nextInt(other.size)]
    }

    private fun running(dt: Float) {
        val share = Rules.RUNNING_SHARE / (Rules.RUN_S * RUNNING_PART * here)
        for (pose in poses) if (pose?.running == true) won = (won + share * dt).coerceAtMost(BEFORE_SPRINT)
    }

    /** Anything passed at any moment around its arrival counts; a child need not be exact. */
    private fun judge() {
        for (thing in things.toList()) {
            val pose = poses[thing.slot]
            if (time >= thing.arrives - rules.early && pose != null && done(thing, pose)) {
                things -= thing
                pass(thing)
            } else if (time > thing.arrives + rules.late) {
                things -= thing
                miss(thing)
            }
        }
    }

    private fun done(thing: Thing, pose: Pose) = when (thing.kind) {
        Kind.HURDLE -> pose.jumping
        Kind.BAR -> pose.ducking
        Kind.PUDDLE -> pose.lane !in thing.lanes
        Kind.DROP -> pose.lane in thing.lanes
    }

    private fun pass(thing: Thing) {
        score[thing.slot]++
        val share = (if (thing.kind == Kind.DROP) Rules.DROPS_SHARE / dropQuota else Rules.THINGS_SHARE / quota) / here
        won = (won + share).coerceAtMost(BEFORE_SPRINT)
        events += Happening.Passed(thing)
    }

    private fun miss(thing: Thing) {
        val costs = rules.hearts > 0 && thing.kind != Kind.DROP
        if (costs) hearts--
        events += Happening.Missed(thing, costs)
    }

    private fun startSprint() {
        // Whatever is still on its way is let through: the finale starts at once.
        things.clear()
        events += Happening.Sprint
    }

    /** Steps fill the pot; in Kid it also fills slowly by itself, so that every finale ends. */
    private fun fill(dt: Float) {
        val here = poses.indices.filter { poses[it] != null }
        val pace = if (here.isEmpty()) 0f
        else here.map { (moves[it].cadence / Rules.SPRINT_CADENCE).coerceAtMost(2f) }.average().toFloat()
        val before = pot
        pot = (pot + dt * (rules.sprintAlone + pace / FILL_S)).coerceAtMost(1f)
        if (before < 1f && pot >= 1f) events += Happening.Filled
    }

    private fun finish() {
        over = true
        val stars = Rules.STARS.count { colour >= it }
        events += Happening.Over(max(stars, rules.minStars))
    }

    private companion object {
        const val FIRST_S = 2f
        const val DROP_EVERY_S = 3.5f
        const val MIN_GAP_S = 0.9f

        /** Running in place this much of the round earns all of running's colour. */
        const val RUNNING_PART = 0.5f

        /** Seconds of steady running that fill the pot. */
        const val FILL_S = 6f
        const val BEFORE_SPRINT = 1f - Rules.SPRINT_SHARE
    }
}
