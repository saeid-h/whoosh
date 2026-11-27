package com.whoosh.tracking

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import kotlin.math.abs

/**
 * Keeps each player in the same slot, and so with the same hero, from picture to picture (ADR 0012).
 * Every player has a follower that looks only around where that player was; what it finds is that
 * player's, as long as it moved no further than a person can. A slow search of the whole picture finds
 * who is there: it seats players, takes a lost one back only where they were last, and lets a late
 * player join. A newcomer therefore never takes a player's place, wherever anybody walks.
 */
class PlayerLock(val wanted: Int) {
    private class Slot(var body: Body, var lostFor: Float) {
        val filter = BodyFilter()
        val left = HandTracker(Side.LEFT)
        val right = HandTracker(Side.RIGHT)
    }

    private val slots = arrayOfNulls<Slot>(wanted)

    /** Where player [slot] was last seen, for its follower to look around; null for nobody. */
    fun last(slot: Int): Body? = slots[slot]?.body

    /** Somebody is missing or lost, so the whole picture is worth searching. */
    val searching: Boolean get() = slots.any { it == null || it.lostFor > 0f }

    /** For sources that see everyone in every picture. */
    fun update(everyone: List<Body>, dt: Float): List<Player> = update(emptyList(), everyone, dt)

    /**
     * [followed] holds what each slot's follower found, by slot; [found] is everyone the search of the
     * whole picture found, when it has just finished.
     */
    fun update(followed: List<Body?>, found: List<Body>?, dt: Float): List<Player> {
        val matched = arrayOfNulls<Body>(wanted)
        slots.forEachIndexed { i, slot ->
            val body = followed.getOrNull(i)?.takeIf(::usable) ?: return@forEachIndexed
            if (slot != null && cost(slot.body, body) <= MAX_JUMP) matched[i] = body
        }
        dropTwins(matched)
        if (found != null) {
            val free = distinct(found.filter(::usable))
                .filter { body -> matched.none { it != null && twins(it, body) } }
                .toMutableList()
            refind(free, matched)
            if (slots.none { it != null }) {
                seat(free.sortedByDescending(::standing).take(wanted).sortedBy { it.shoulders.x }, matched)
            } else {
                while (slots.any { it == null } && joinLate(free, matched)) Unit
            }
        }
        return slots.indices.mapNotNull { i -> advance(i, matched[i], dt) }
    }

    /** Two followers on one person: the one it moved least for keeps them. */
    private fun dropTwins(matched: Array<Body?>) {
        for (i in matched.indices) for (j in i + 1 until matched.size) {
            val a = matched[i] ?: continue
            val b = matched[j] ?: continue
            if (!twins(a, b)) continue
            val keepFirst = cost(slots[i]!!.body, a) <= cost(slots[j]!!.body, b)
            if (keepFirst) matched[j] = null else matched[i] = null
        }
    }

    /** A lost player is taken back only near where they were, by a body of their size. */
    private fun refind(free: MutableList<Body>, matched: Array<Body?>) {
        val pairs = slots.flatMapIndexed { i, slot ->
            if (slot == null || matched[i] != null) emptyList()
            else free.filter { sameSize(slot.body, it) }.map { Triple(i, it, cost(slot.body, it)) }
        }
        for ((i, body, cost) in pairs.sortedBy { it.third }) {
            val reach = MAX_JUMP + REACH_PER_S * slots[i]!!.lostFor
            if (cost > reach || matched[i] != null || body !in free) continue
            matched[i] = body
            free.remove(body)
        }
    }

    private fun seat(bodies: List<Body>, matched: Array<Body?>) {
        bodies.forEachIndexed { i, body ->
            slots[i] = Slot(body, 0f)
            matched[i] = body
        }
    }

    /** True when somebody joined. */
    private fun joinLate(free: MutableList<Body>, matched: Array<Body?>): Boolean {
        val open = slots.indexOfFirst { it == null }
        val sizes = slots.filterNotNull().map { it.body.scale }
        // A bystander at the back is much smaller than the players in front.
        val body = free.filter { it.scale >= sizes.min() * JOIN_SIZE }.maxByOrNull(::standing) ?: return false
        slots[open] = Slot(body, 0f)
        matched[open] = body
        free.remove(body)
        return true
    }

    private fun advance(i: Int, body: Body?, dt: Float): Player? {
        val slot = slots[i] ?: return null
        if (body == null) {
            slot.lostFor += dt
            if (slot.lostFor > FORGET_S) slots[i] = null
            return null
        }
        // After a gap the filter would glide in from the old place.
        val step = if (slot.lostFor > 0f) dt + slot.lostFor else dt
        slot.lostFor = 0f
        val smooth = slot.filter.filter(body, step)
        slot.body = smooth
        return Player(i, smooth, slot.left.update(smooth, step), slot.right.update(smooth, step))
    }

    /** The model sometimes reports one person twice. */
    private fun distinct(bodies: List<Body>): List<Body> =
        bodies.fold(emptyList()) { kept, body -> if (kept.any { twins(it, body) }) kept else kept + body }

    private fun twins(a: Body, b: Body) = (a.shoulders - b.shoulders).length < minOf(a.scale, b.scale) * TWIN

    private fun sameSize(a: Body, b: Body) = b.scale in a.scale / SIZE_RATIO..a.scale * SIZE_RATIO

    private fun usable(b: Body) =
        minOf(b[Joint.LEFT_SHOULDER].seen, b[Joint.RIGHT_SHOULDER].seen) >= Body.SEEN

    private fun standing(b: Body) = b.scale - 0.15f * abs(b.shoulders.x / Stage.WIDTH - 0.5f)

    private fun cost(a: Body, b: Body) =
        (a.shoulders - b.shoulders).length / a.scale + abs(a.scale - b.scale) / a.scale

    private companion object {
        const val TWIN = 0.5f
        const val MAX_JUMP = 1.6f

        /** How much further, in shoulder widths, a lost player may have gone for each second lost. */
        const val REACH_PER_S = 3f

        /** A lost player found again is no more than this much bigger or smaller. */
        const val SIZE_RATIO = 1.4f
        const val JOIN_SIZE = 0.5f
        const val FORGET_S = 2f
    }
}
