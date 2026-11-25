package com.whoosh.tracking

import com.whoosh.game.Tracked
import com.whoosh.render.CutOut
import com.whoosh.render.Picture

/**
 * A picture together with the bodies found in it, and where exactly they are when that is asked for.
 * Whoever receives it closes the picture.
 */
class Seen(
    val picture: Picture?,
    val framing: Framing,
    val tracked: Tracked,
    val cutOuts: List<CutOut> = emptyList(),
)

/** Where the players come from: the camera, a recording, or a script. */
interface TrackingSource {
    /** [onSeen] is called on the source's own thread. */
    fun start(onSeen: (Seen) -> Unit)

    fun stop()
}
