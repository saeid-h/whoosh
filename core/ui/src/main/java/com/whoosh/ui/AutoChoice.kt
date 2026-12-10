package com.whoosh.ui

/**
 * A default that chooses itself when nobody chooses, so that a child who does not decide is not left
 * waiting. It counts only while somebody is there, and starts over whenever a hand is on a choice:
 * someone is deciding.
 */
class AutoChoice(private val seconds: Float = Tokens.AUTO_S) {
    private var waited = 0f
    private var done = false

    val part: Float get() = (waited / seconds).coerceIn(0f, 1f)

    /** True once, when the wait is over. */
    fun update(dt: Float, present: Boolean, deciding: Boolean): Boolean {
        if (done) return false
        if (deciding) {
            waited = 0f
            return false
        }
        if (!present) return false
        waited += dt
        done = waited >= seconds
        return done
    }
}
