package com.whoosh.audio

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TracksTest {
    @Test
    fun everyFileIsATrackAndEveryTrackAFile() {
        val files = File("src/main/assets/music").list().orEmpty().toSortedSet()
        assertEquals(files, Tracks.all.map { it.file }.toSortedSet())
    }

    @Test
    fun everyMoodHasMusic() =
        assertTrue(Mood.entries.all { mood -> Tracks.all.any { mood in it.moods } })

    @Test
    fun theVoiceScriptHasEveryLineInBothLanguages() {
        val rows = File("../../docs/voice-script.md").readLines()
            .mapNotNull { Regex("^\\| `(\\w+)` \\| (.+) \\| (.+) \\|$").find(it)?.groupValues }
        assertEquals(Line.entries.map { it.name.lowercase() }, rows.map { it[1] })
        assertTrue(rows.all { it[2].isNotBlank() && it[3].isNotBlank() })
    }
}
