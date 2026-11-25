package com.whoosh.ui

import android.os.SystemClock
import com.whoosh.audio.Part
import com.whoosh.audio.Song

/** The song of a round: where it is now, and where it was for the player in a picture. */
class SongRun(private val kit: Kit, song: Song, val part: Part) {
    private var silent = 0f
    private var heard = false
    private var paused = false

    /** Where the song is, for drawing. */
    var time = part.from
        private set

    init {
        kit.deck.start(song, part.from)
    }

    /** For each drawn frame. */
    fun update(dt: Float) {
        val playing = kit.deck.at(System.nanoTime())
        if (playing != null) {
            time = playing
            heard = true
            silent = 0f
        } else if (heard && !paused) {
            // The song ran out, or another app took the sound: the round must still end.
            silent += dt
        }
    }

    /**
     * What the players in a picture taken at [pictureNs] were hearing, less the delay until they could hear
     * and see it. Null while the song is not playing.
     */
    fun heardAt(pictureNs: Long): Float? {
        if (silent > SILENT_S) return part.to + 1f
        // Pictures are stamped by the clock that counts sleep; the song by the one that does not.
        val seenAt = pictureNs - (SystemClock.elapsedRealtimeNanos() - System.nanoTime())
        return kit.deck.at(seenAt)?.let { it - kit.delayS() }
    }

    val left: Float get() = ((part.to - time) / (part.to - part.from)).coerceIn(0f, 1f)

    fun pause() {
        paused = true
        kit.deck.pause()
    }

    fun resume() {
        paused = false
        kit.deck.resume()
    }

    fun stop() {
        kit.deck.stop()
    }

    private companion object {
        const val SILENT_S = 2f
    }
}
