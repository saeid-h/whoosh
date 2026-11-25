package com.whoosh.game

/**
 * Counts deliberate swings of one hand. Speeds and lengths are in body scales so that a child and an
 * adult swing alike. Leaving a swing needs a clearly lower speed than entering it, otherwise jitter
 * at the threshold would count one swing several times.
 */
class SlashDetector(private val minSpeed: Float, private val minLength: Float = 0.8f) {
    private var start: Vec2? = null
    private var counted = false

    var active = false
        private set

    /** True once per swing, as soon as it is long enough to be meant. */
    fun update(hand: Hand?, scale: Float): Boolean {
        if (hand == null) return reset()
        val speed = hand.velocity.length / scale
        if (!active && speed >= minSpeed) {
            active = true
            start = hand.from
        }
        if (active && speed < minSpeed * EXIT) return reset()
        // Distance from the start, not path length: a trembling hand travels far but gets nowhere.
        val way = hand.at - (start ?: return false)
        // Between two pictures a hand can turn round without ever looking slow.
        if (way.x * hand.velocity.x + way.y * hand.velocity.y < 0f) return reset()
        val reach = way.length / scale
        if (counted || reach < minLength) return false
        counted = true
        return true
    }

    private fun reset(): Boolean {
        active = false
        counted = false
        start = null
        return false
    }

    private companion object {
        const val EXIT = 0.6f
    }
}
