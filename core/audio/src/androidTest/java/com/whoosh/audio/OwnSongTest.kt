package com.whoosh.audio

import android.net.Uri
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * A song from the phone, in the formats people have. Needs one song of 120 beats a minute, pushed by hand
 * as `/data/local/tmp/whoosh-song.mp3` and `.m4a`.
 */
class OwnSongTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun add(shelf: SongShelf, file: File): Song {
        val uri = Uri.fromFile(file)
        shelf.add(uri)
        val song = shelf.songs.first { it.uri == uri }
        val end = SystemClock.elapsedRealtime() + 20_000
        while (shelf.beats(song) == null && !shelf.hopeless(song) && SystemClock.elapsedRealtime() < end) Thread.sleep(50)
        return song
    }

    @Test
    fun findsTheBeatsOfASongFromThePhone() {
        for (kind in listOf("mp3", "m4a")) {
            val file = File("/data/local/tmp/whoosh-song.$kind")
            assumeTrue("no $kind pushed", file.canRead())
            val shelf = SongShelf(context)
            try {
                val map = shelf.beats(add(shelf, file))
                assertNotNull(kind, map)
                assertEquals(kind, 120f, 60 / map!!.period, 1f)
                assertTrue("remembered", SongShelf(context).songs.any { it.uri == Uri.fromFile(file) })
            } finally {
                shelf.removeOwn()
            }
        }
    }

    @Test
    fun aFileThatIsNoSongIsRefused() {
        val file = File(context.cacheDir, "no-song.mp3").apply { writeText("not music") }
        val shelf = SongShelf(context)
        try {
            val song = add(shelf, file)
            assertTrue(shelf.hopeless(song))
            assertFalse(shelf.beats(song) != null)
        } finally {
            shelf.removeOwn()
        }
    }
}
