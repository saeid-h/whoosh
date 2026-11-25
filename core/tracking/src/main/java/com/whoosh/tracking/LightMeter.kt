package com.whoosh.tracking

/**
 * Chooses 60 or 30 pictures a second. 60 keeps fast arms sharp but gives each picture half the light;
 * in a dim room that turns into noise the pose model cannot read.
 */
class LightMeter {
    private var since = 0L
    var fps = 60
        private set

    /** Returns true when [fps] changed. [gain] is the sensor sensitivity (ISO) the camera chose. */
    fun update(gain: Int, timeNs: Long): Boolean {
        val wants = if (fps == 60) gain < TOO_DARK else gain < BRIGHT_AGAIN
        val change = wants != (fps == 60)
        if (!change) {
            since = 0L
            return false
        }
        if (since == 0L) since = timeNs
        if (timeNs - since < HOLD_NS) return false
        since = 0L
        fps = if (fps == 60) 30 else 60
        return true
    }

    private companion object {
        const val TOO_DARK = 2500
        // Twice the light per picture at 30 means half the gain, so the way back needs a clear margin.
        const val BRIGHT_AGAIN = 700
        const val HOLD_NS = 2_000_000_000L
    }
}
