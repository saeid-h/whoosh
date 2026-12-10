package com.whoosh.tracking

/**
 * How many pictures a second are worth their heat. Together with sending the picture to a TV, tracking
 * at full speed makes the phone hot in ten minutes; only a round in progress needs it. A [party] follows
 * up to four people, four times the work, so it never goes to full speed (ADR 0016).
 */
class Pace(private val party: Boolean = false) {
    /** A round is on, or about to be. */
    @Volatile var lively = false

    /** Android's thermal status; 2 is where it starts to warn. */
    @Volatile var heat = 0

    val hot: Boolean get() = heat >= HOT

    /**
     * Android's "severe": the phone slows itself down and tracking comes unevenly, taking the drawing
     * with it. Asking for less keeps the picture on the TV smooth.
     */
    private val severe: Boolean get() = heat >= SEVERE

    private var alone = 0f

    /** [dt] is the time since the last picture that was looked at. */
    fun update(dt: Float, players: Int) {
        alone = if (players > 0) 0f else alone + dt
    }

    /** Pictures a second to look at. */
    val wanted: Int
        get() = when {
            alone > ALONE_S -> IDLE
            severe -> QUARTER
            !lively || hot || party -> HALF
            else -> FULL
        }

    /** How often the whole picture may be searched for someone missing; each search takes about 70 ms. */
    val searchEveryNs: Long get() = if (severe) SEARCH_SEVERE_NS else SEARCH_NS

    /** Whether a picture [sinceNs] after the last one is due. Half a frame early is close enough. */
    fun due(sinceNs: Long): Boolean = sinceNs >= 1_000_000_000L / wanted - SLACK_NS

    private companion object {
        const val ALONE_S = 8f
        const val IDLE = 10

        /** Every second picture of the camera at 30. */
        const val QUARTER = 15
        const val HALF = 30
        const val FULL = 60
        const val HOT = 2
        const val SEVERE = 3
        const val SLACK_NS = 8_000_000L
        const val SEARCH_NS = 330_000_000L
        const val SEARCH_SEVERE_NS = 1_000_000_000L
    }
}
