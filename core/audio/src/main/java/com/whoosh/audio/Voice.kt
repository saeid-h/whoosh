package com.whoosh.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock

/** What the recorded voice can say. The file is the name in lower case; docs/voice-script.md has the words. */
enum class Line {
    WELCOME, HOW_MANY, TURN_PHONE, KID_OR_HERO, PICK_HERO, PICK_SONG,
    LION, OWL, ROBOT, TRICERATOPS,
    STEP_IN, STEP_BACK, MORE_LIGHT, THREE, TWO, ONE, GO,
    GREAT_1, GREAT_2, GREAT_3, GREAT_4, GREAT_5,
    SUPER_HANDS, INK, GIANT, KASPLASH, BOOM,
    DANCE, WATCH_ME, YOUR_TURN, TOGETHER, YOU_LEAD,
    WATCH_OUT, BIG_BALLOON,
    FREEZE,
    STAR_1, STAR_2, STAR_3, NEW_PICTURE, BOOK_DONE, PAUSED,
}

/**
 * The family's own voice. Recordings are not in the repository, so any line may be missing; then there is
 * silence and the pictures must do. One line at a time.
 */
class Voice(private val context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
    ).build()
    private var ids = emptyMap<Line, Int>()
    private var busyUntil = 0L

    var muted = false

    /** [language] is `en` or `fa`. */
    fun load(language: String) {
        val files = context.assets.list("voice/$language").orEmpty().toSet()
        ids = Line.entries.filter { file(it) in files }.associateWith { line ->
            context.assets.openFd("voice/$language/${file(line)}").use { pool.load(it, 1) }
        }
    }

    /** Dropped while another line is being said, unless it [matters] more. */
    fun say(line: Line, matters: Boolean = false) {
        val id = ids[line] ?: return
        val now = SystemClock.uptimeMillis()
        if (muted || (!matters && now < busyUntil)) return
        busyUntil = now + BUSY_MS
        pool.play(id, 1f, 1f, 2, 0, 1f)
    }

    /** Any of the praises. */
    fun praise(pick: Int) = say(PRAISE[Math.floorMod(pick, PRAISE.size)])

    fun release() = pool.release()

    companion object {
        fun file(line: Line) = line.name.lowercase() + ".ogg"

        private val PRAISE = listOf(Line.GREAT_1, Line.GREAT_2, Line.GREAT_3, Line.GREAT_4, Line.GREAT_5)
        private const val BUSY_MS = 1400L
    }
}
