package com.whoosh.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

enum class Sfx {
    SWISH, SPLAT, COMBO, INK, SUPER, THUD, KASPLASH, TICK, GO, CHOOSE, STAR, MISS, DRUM, CYMBAL, BOOM,
    LION, OWL, ROBOT, TRICERATOPS, POP, BOING,
}

/** Short sounds, over whatever music is playing. Takes no audio focus, so Spotify keeps playing. */
class Sounds(context: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(12)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids = Sfx.entries.associateWith { sfx ->
        context.assets.openFd("sfx/${sfx.name.lowercase()}.wav").use { pool.load(it, 1) }
    }

    var muted = false

    /** [pitch] 0.5 to 2. A little variety keeps many splats from sounding like a machine. */
    fun play(sfx: Sfx, volume: Float = 1f, pitch: Float = 1f) {
        if (muted) return
        pool.play(ids.getValue(sfx), volume, volume, 1, 0, pitch)
    }

    fun release() = pool.release()
}
