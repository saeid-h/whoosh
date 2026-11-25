package com.whoosh.ui

import com.whoosh.game.Vec2

/**
 * Choosing by holding a hand still on a target. Leaving it starts over; a short wobble does not. A hand
 * that is already there when the target appears must leave first: it is still there from the last
 * choice.
 */
class HoldTimer(private val seconds: Float = Tokens.HOLD_S) {
    private var armed = false
    private var held = 0f
    private var away = 0f

    val part: Float get() = (held / seconds).coerceIn(0f, 1f)

    /** True once, when the hold is complete. */
    fun update(dt: Float, hands: List<Vec2>, at: Vec2, radius: Float): Boolean {
        val on = hands.any { (it - at).length <= radius }
        if (!armed) {
            armed = !on
            return false
        }
        if (on) {
            away = 0f
            val before = held
            held += dt
            return before < seconds && held >= seconds
        }
        away += dt
        if (away > WOBBLE_S) held = 0f
        return false
    }

    private companion object {
        const val WOBBLE_S = 0.2f
    }
}
