package com.whoosh.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import java.io.File
import java.io.IOException
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** A song for the beat game. [uri] is null for a bundled one. */
data class Song(val id: String, val title: String, val file: String?, val uri: Uri?)

/** The songs to choose from, and where their beats are. */
class SongShelf(private val context: Context) {
    private val worker = Executors.newSingleThreadExecutor()
    private val maps = ConcurrentHashMap<String, BeatMap>()
    private val failed = ConcurrentHashMap.newKeySet<String>()
    private val folder = File(context.filesDir, "beats").apply { mkdirs() }
    private val settings = context.getSharedPreferences("songs", Context.MODE_PRIVATE)

    private val bundled = Tracks.all.filter { Mood.BEAT in it.moods }
        .map { Song(it.file, it.title, it.file, null) }

    @Volatile private var own = readOwn()

    /** The family's own songs first. */
    val songs: List<Song> get() = own + bundled

    fun beats(song: Song): BeatMap? = maps[song.id]

    /** True when no beat could be found, or the file is gone or locked to another app. */
    fun hopeless(song: Song): Boolean = song.id in failed

    /** Finds the beats once and remembers them. */
    fun prepare(song: Song) {
        if (maps.containsKey(song.id) || song.id in failed) return
        worker.execute {
            val file = File(folder, song.id.hashCode().toUInt().toString(16) + ".$VERSION.txt")
            try {
                val map = if (file.exists()) BeatMap.read(file.readText()) else find(song)?.also { file.writeText(it.write()) }
                if (map == null) failed += song.id else maps[song.id] = map
            } catch (e: Exception) {
                // A song file can be broken in any way; the game then offers another song.
                Log.w(TAG, "cannot read ${song.title}", e)
                failed += song.id
            }
        }
    }

    private fun find(song: Song): BeatMap? {
        val began = System.nanoTime()
        val map = BeatTracker.track(Decoder(context).mono(song))
        Log.i(TAG, "${song.title}: ${map?.beats?.size} beats, ${map?.let { 60 / it.period }} bpm, " +
            "${(System.nanoTime() - began) / 1_000_000} ms")
        return map
    }

    /** [uri] comes from the system's file picker, with lasting permission. */
    fun add(uri: Uri) {
        if (own.any { it.uri == uri }) return
        val title = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
            ?.substringBeforeLast('.') ?: "?"
        own = own + Song(uri.toString(), title, null, uri)
        saveOwn()
        prepare(own.last())
    }

    fun removeOwn() {
        own = emptyList()
        saveOwn()
    }

    private fun readOwn(): List<Song> = settings.getStringSet("own", emptySet()).orEmpty().map { line ->
        val (uri, title) = line.split("\n", limit = 2)
        Song(uri, title, null, Uri.parse(uri))
    }.sortedBy { it.title }

    private fun saveOwn() =
        settings.edit().putStringSet("own", own.map { "${it.uri}\n${it.title}" }.toSet()).apply()

    private companion object {
        const val TAG = "Whoosh.Songs"

        /** Raise when the beat tracker changes, so that remembered beats are found again. */
        const val VERSION = 1
    }
}

/** Turns any audio file the phone can play into mono samples for the beat tracker. */
internal class Decoder(private val context: Context) {
    fun mono(song: Song): FloatArray {
        val extractor = MediaExtractor()
        try {
            if (song.file != null) {
                context.assets.openFd("music/${song.file}").use {
                    extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
            } else {
                extractor.setDataSource(context, checkNotNull(song.uri), null)
            }
            val index = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
            } ?: throw IOException("no audio")
            extractor.selectTrack(index)
            return decode(extractor, extractor.getTrackFormat(index))
        } finally {
            extractor.release()
        }
    }

    private fun decode(extractor: MediaExtractor, format: MediaFormat): FloatArray {
        val codec = MediaCodec.createDecoderByType(checkNotNull(format.getString(MediaFormat.KEY_MIME)))
        val out = Resampler(BeatTracker.RATE, MAX_S)
        try {
            codec.configure(format, null, null, 0)
            codec.start()
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val info = MediaCodec.BufferInfo()
            var fed = false
            while (!out.full) {
                if (!fed) {
                    val i = codec.dequeueInputBuffer(WAIT_US)
                    if (i >= 0) {
                        val size = extractor.readSampleData(checkNotNull(codec.getInputBuffer(i)), 0)
                        fed = size < 0
                        codec.queueInputBuffer(
                            i, 0, size.coerceAtLeast(0), extractor.sampleTime.coerceAtLeast(0),
                            if (fed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0,
                        )
                        extractor.advance()
                    }
                }
                val o = codec.dequeueOutputBuffer(info, WAIT_US)
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    rate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else if (o >= 0) {
                    val buffer = checkNotNull(codec.getOutputBuffer(o))
                    buffer.position(info.offset).limit(info.offset + info.size)
                    val shorts = buffer.order(ByteOrder.nativeOrder()).asShortBuffer()
                    while (shorts.remaining() >= channels) {
                        var sum = 0f
                        repeat(channels) { sum += shorts.get() }
                        out.put(sum / channels / 32768f, rate)
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            return out.take()
        } finally {
            codec.release()
        }
    }

    private companion object {
        const val WAIT_US = 10_000L

        /** Longer songs are cut: the game never plays more. */
        const val MAX_S = 420
    }
}

/** Averages samples down to a lower rate. Enough for finding beats; nobody listens to it. */
internal class Resampler(private val rate: Int, seconds: Int) {
    private val data = FloatArray(rate * seconds)
    private var count = 0
    private var sum = 0f
    private var summed = 0
    private var phase = 0

    val full: Boolean get() = count >= data.size

    fun put(sample: Float, from: Int) {
        sum += sample
        summed++
        phase += rate
        while (phase >= from && !full) {
            phase -= from
            data[count++] = if (summed > 0) sum / summed else sample
            sum = 0f
            summed = 0
        }
    }

    fun take(): FloatArray = data.copyOf(count)
}
