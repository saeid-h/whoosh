package com.whoosh.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import java.io.IOException

/**
 * Background music. While [on] is false it neither plays nor takes audio focus, so that Spotify or
 * anything else keeps playing under the sound effects. Main thread only.
 */
class Music(private val context: Context) {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val manager = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener(::onFocus)
        .build()
    private var player: MediaPlayer? = null
    private var mood: Mood? = null
    private var visible = false
    private val next = HashMap<Mood, Int>()

    var on = true
        set(value) {
            field = value
            refresh(restart = false)
        }

    /** The same mood again keeps its track; null is silence. */
    fun play(new: Mood?) {
        if (new == mood) return
        mood = new
        refresh(restart = true)
    }

    fun show(isVisible: Boolean) {
        visible = isVisible
        refresh(restart = false)
    }

    fun release() = quiet()

    private fun refresh(restart: Boolean) {
        val want = mood.takeIf { on && visible } ?: return quiet()
        if (player != null && !restart) return
        close()
        // Refused during a call: then there is no music rather than music over a voice.
        if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        val choices = Tracks.all.filter { want in it.moods }
        val turn = next.getOrDefault(want, 0)
        next[want] = turn + 1
        player = open(choices[turn % choices.size])
    }

    private fun open(track: Track): MediaPlayer? = try {
        MediaPlayer().apply {
            setAudioAttributes(attributes)
            context.assets.openFd("music/${track.file}").use { setDataSource(it) }
            isLooping = true
            setVolume(VOLUME, VOLUME)
            setOnPreparedListener { it.start() }
            prepareAsync()
        }
    } catch (e: IOException) {
        Log.w("Whoosh.Music", "cannot play ${track.file}", e)
        null
    }

    private fun onFocus(change: Int) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) player?.start() else player?.pause()
    }

    private fun quiet() {
        close()
        manager.abandonAudioFocusRequest(focus)
    }

    private fun close() {
        player?.release()
        player = null
    }

    private companion object {
        /** Under the effects, which carry the game. */
        const val VOLUME = 0.55f
    }
}
