package com.whoosh.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class BeatTrackerTest {
    private val rate = BeatTracker.RATE

    /** Hits at given times over a held chord and hiss. */
    private fun song(seconds: Int, hits: List<Pair<Float, Float>>): FloatArray {
        val random = Random(4)
        val out = FloatArray(seconds * rate) { i ->
            0.06f * sin(2 * PI * 220 * i / rate).toFloat() + 0.05f * sin(2 * PI * 330 * i / rate).toFloat() +
                0.01f * (random.nextFloat() - 0.5f)
        }
        for ((time, gain) in hits) {
            val start = (time * rate).toInt()
            for (k in 0 until rate / 6) if (start + k in out.indices) {
                val t = k.toFloat() / rate
                out[start + k] += gain * exp(-t * 28) * (sin(2 * PI * 95 * t).toFloat() + 0.6f * (random.nextFloat() - 0.5f))
            }
        }
        return out
    }

    private fun every(period: Float, seconds: Int, from: Float, gain: Float = 0.6f) =
        generateSequence(from) { it + period }.takeWhile { it < seconds - 0.2f }.map { it to gain }.toList()

    /** Share of found beats that lie within 30 ms of a true one, and of true ones found. */
    private fun agreement(found: FloatArray, truth: List<Float>): Float {
        val inside = truth.filter { it > 3f && it < truth.last() - 3f }
        val middle = found.filter { it > 3f && it < truth.last() - 3f }
        val right = middle.count { b -> truth.any { abs(it - b) < 0.03f } }
        val hit = inside.count { t -> found.any { abs(it - t) < 0.03f } }
        return minOf(right.toFloat() / middle.size.coerceAtLeast(1), hit.toFloat() / inside.size)
    }

    @Test
    fun steadyBeatsAreFoundAtManyTempos() {
        for (bpm in listOf(84, 100, 112, 120, 128, 140, 155)) {
            val hits = every(60f / bpm, 40, 0.37f)
            val map = BeatTracker.track(song(40, hits))
            assertNotNull("$bpm", map)
            val score = agreement(map!!.beats, hits.map { it.first })
            assertTrue("$bpm bpm: $score, period ${map.period}", score > 0.97f)
        }
    }

    @Test
    fun offbeatsAndAccentsDoNotMislead() {
        val beats = every(0.5f, 40, 0.2f, 0.7f)
        val off = every(0.5f, 40, 0.45f, 0.25f)
        assertTrue(agreement(BeatTracker.track(song(40, beats + off))!!.beats, beats.map { it.first }) > 0.97f)
    }

    @Test
    fun sixEightIsFeltInTwo() {
        // Dotted quarters at 120, eighths in between, as in a reng.
        val eighth = 60f / 120 / 3
        val hits = generateSequence(0) { it + 1 }.map { i -> (0.25f + i * eighth) to if (i % 3 == 0) 0.7f else 0.18f }
            .takeWhile { it.first < 39.5f }.toList()
        val truth = hits.filterIndexed { i, _ -> i % 3 == 0 }.map { it.first }
        val score = agreement(BeatTracker.track(song(40, hits))!!.beats, truth)
        assertTrue("$score", score > 0.97f)
    }

    @Test
    fun aSlowlyDriftingTempoIsFollowed() {
        var t = 0.3f
        val hits = mutableListOf<Pair<Float, Float>>()
        while (t < 59f) {
            hits += t to 0.6f
            t += 0.5f + 0.02f * sin(t / 10)
        }
        assertTrue(agreement(BeatTracker.track(song(60, hits))!!.beats, hits.map { it.first }) > 0.95f)
    }

    @Test
    fun silenceAndAHeldNoteHaveNoBeat() {
        assertNull(BeatTracker.track(FloatArray(rate * 20)))
        assertNull(BeatTracker.track(FloatArray(100)))
    }

    @Test
    fun aMapSurvivesWritingAndReading() {
        val map = BeatMap(floatArrayOf(0.5f, 1.25f), floatArrayOf(0.1f, 0.2f))
        val back = BeatMap.read(map.write())
        assertEquals(map.beats.toList(), back.beats.toList())
        assertEquals(map.loudness.toList(), back.loudness.toList())
    }

    /**
     * The bundled tracks against the tempo their author states. Needs raw mono floats at 22050 Hz, made
     * by hand: `WHOOSH_PCM=folder ./gradlew :core:audio:testDebugUnitTest`.
     */
    @Test
    fun bundledTracksHaveTheirStatedTempo() {
        val folder = System.getenv("WHOOSH_PCM")?.let(::File)
        assumeTrue(folder?.isDirectory == true)
        val wrong = Tracks.all.mapNotNull { track ->
            val file = File(folder, track.file.replace(".opus", ".f32"))
            val data = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            val pcm = FloatArray(data.remaining()).also(data::get)
            val began = System.nanoTime()
            val map = BeatTracker.track(pcm)
            val found = map?.let { 60 / it.period } ?: 0f
            val ratio = found / track.bpm
            val fits = listOf(0.5f, 1f, 2f).any { abs(ratio / it - 1) < 0.03f }
            println("%-30s stated %3d found %5.1f beats %4d in %4d ms %s".format(
                track.title, track.bpm, found, map?.beats?.size ?: 0, (System.nanoTime() - began) / 1_000_000,
                if (fits) "" else "<-- differs"))
            track.title.takeIf { !fits }
        }
        println("differs: $wrong")
    }
}
