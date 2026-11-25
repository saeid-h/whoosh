package com.whoosh.tracking

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import kotlin.math.abs

/**
 * Keeps each player in the same slot from picture to picture. The pose model lists people in no
 * stable order and also finds bystanders, so slots are matched by place and size, and a free slot is
 * only taken by someone large and near the middle.
 */
class PlayerLock(val wanted: Int) {
    private class Slot(var body: Body, var lostFor: Float) {
        val filter = BodyFilter()
        val left = HandTracker(Side.LEFT)
        val right = HandTracker(Side.RIGHT)
    }

    private val slots = arrayOfNulls<Slot>(wanted)

    fun update(found: List<Body>, dt: Float): List<Player> {
        val free = distinct(found.filter(::usable)).toMutableList()
        val matched = match(free)
        if (slots.none { it != null }) {
            seat(free.sortedByDescending(::standing).take(wanted).sortedBy { it.shoulders.x }, matched)
        } else if (slots.any { it == null }) {
            joinLate(free, matched)
        }
        return slots.indices.mapNotNull { i -> advance(i, matched[i], dt) }
    }

    /** The model sometimes reports one person twice. */
    private fun distinct(bodies: List<Body>): List<Body> =
        bodies.fold(emptyList()) { kept, body ->
            val twin = kept.any { (it.shoulders - body.shoulders).length < body.scale * TWIN }
            if (twin) kept else kept + body
        }

    private fun match(free: MutableList<Body>): Array<Body?> {
        val matched = arrayOfNulls<Body>(wanted)
        val pairs = slots.flatMapIndexed { i, slot ->
            if (slot == null) emptyList() else free.map { Triple(i, it, cost(slot.body, it)) }
        }
        for ((i, body, cost) in pairs.sortedBy { it.third }) {
            if (cost > MAX_JUMP || matched[i] != null || body !in free) continue
            matched[i] = body
            free.remove(body)
        }
        return matched
    }

    private fun seat(bodies: List<Body>, matched: Array<Body?>) {
        bodies.forEachIndexed { i, body ->
            slots[i] = Slot(body, 0f)
            matched[i] = body
        }
    }

    private fun joinLate(free: List<Body>, matched: Array<Body?>) {
        val open = slots.indexOfFirst { it == null }
        val sizes = slots.filterNotNull().map { it.body.scale }
        // A bystander at the back is much smaller than the players in front.
        val body = free.filter { it.scale >= sizes.min() * JOIN_SIZE }.maxByOrNull(::standing) ?: return
        slots[open] = Slot(body, 0f)
        matched[open] = body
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

    private fun usable(b: Body) =
        minOf(b[Joint.LEFT_SHOULDER].seen, b[Joint.RIGHT_SHOULDER].seen) >= Body.SEEN

    private fun standing(b: Body) = b.scale - 0.15f * abs(b.shoulders.x / Stage.WIDTH - 0.5f)

    private fun cost(a: Body, b: Body) =
        (a.shoulders - b.shoulders).length / a.scale + abs(a.scale - b.scale) / a.scale

    private companion object {
        const val TWIN = 0.5f
        const val MAX_JUMP = 1.6f
        const val JOIN_SIZE = 0.5f
        const val FORGET_S = 2f
    }
}
