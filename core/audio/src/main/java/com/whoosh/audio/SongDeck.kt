package com.whoosh.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.IOException

/** Plays one song and says exactly where in it the phone is. Commands may come from any thread. */
class SongDeck(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val manager = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes).setOnAudioFocusChangeListener { }.build()
    private var player: MediaPlayer? = null

    /** Where the song was at which moment of `System.nanoTime()`; null while not playing. */
    @Volatile private var anchor: Anchor? = null

    private class Anchor(val songS: Float, val nanos: Long)

    var muted = false

    fun start(song: Song, fromS: Float) = main.post {
        close()
        manager.requestAudioFocus(focus)
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(attributes)
                if (song.file != null) context.assets.openFd("music/${song.file}").use { setDataSource(it) }
                else setDataSource(context, checkNotNull(song.uri))
                if (muted) setVolume(0f, 0f) else setVolume(VOLUME, VOLUME)
                setOnPreparedListener { it.seekTo((fromS * 1000).toLong(), MediaPlayer.SEEK_CLOSEST) }
                setOnSeekCompleteListener {
                    it.start()
                    watch()
                }
                setOnCompletionListener { anchor = null }
                prepareAsync()
            }
        } catch (e: IOException) {
            Log.w("Whoosh.Songs", "cannot play ${song.title}", e)
        }
    }

    fun pause() = main.post {
        player?.pause()
        anchor = null
    }

    fun resume() = main.post {
        player?.start()
        watch()
    }

    fun stop() = main.post {
        close()
        manager.abandonAudioFocusRequest(focus)
    }

    /** Seconds into the song at a moment of `System.nanoTime()`, or null when it is not playing. */
    fun at(nanos: Long): Float? = anchor?.let { it.songS + (nanos - it.nanos) / 1e9f }

    /** Asks the player now and then; in between the phone's clock is steadier than asking. */
    private fun watch() {
        main.removeCallbacksAndMessages(WATCH)
        val playing = player ?: return
        val stamp = playing.timestamp
        if (playing.isPlaying && stamp != null && stamp.mediaClockRate > 0f) {
            anchor = Anchor(stamp.anchorMediaTimeUs / 1e6f, stamp.anchorSystemNanoTime)
        }
        main.postDelayed(::watch, WATCH, if (anchor == null) 30L else 500L)
    }

    private fun close() {
        main.removeCallbacksAndMessages(WATCH)
        anchor = null
        player?.release()
        player = null
    }

    private companion object {
        val WATCH = Any()
        const val VOLUME = 0.85f
    }
}
