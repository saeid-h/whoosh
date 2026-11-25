package com.whoosh.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The part of a song that is played. */
data class Part(val from: Float, val to: Float)

/** When the beats of a song fall, in seconds, and how loud the song is around each. */
class BeatMap(val beats: FloatArray, val loudness: FloatArray) {
    init {
        require(beats.size == loudness.size)
    }

    /** Seconds from beat to beat. */
    val period: Float
        get() = if (beats.size < 2) 0.5f else beats.toList().zipWithNext { a, b -> b - a }.sorted().let { it[it.size / 2] }

    /** The loudest stretch of [length] seconds: usually where a song is most fun. */
    fun part(length: Float): Part {
        val first = beats.first()
        val last = beats.last()
        if (last - first <= length) return Part((first - 0.5f).coerceAtLeast(0f), last + 1f)
        val start = beats.indices.filter { beats[it] + length <= last }.maxBy { i ->
            var sum = 0f
            var j = i
            while (j < beats.size && beats[j] < beats[i] + length) sum += loudness[j++]
            sum / (j - i)
        }
        return Part((beats[start] - 0.5f).coerceAtLeast(0f), beats[start] + length)
    }

    fun write(): String = beats.indices.joinToString("\n") { "${beats[it]} ${loudness[it]}" }

    companion object {
        fun read(text: String): BeatMap {
            val rows = text.lines().filter { it.isNotBlank() }.map { it.split(" ") }
            return BeatMap(
                FloatArray(rows.size) { rows[it][0].toFloat() }, FloatArray(rows.size) { rows[it][1].toFloat() },
            )
        }
    }
}

/**
 * Finds the beats of a whole song (after Ellis, 2007): how much new sound starts at each moment, the
 * tempo that explains it best, then the chain of moments that fits both. Plain Kotlin, no Android.
 */
object BeatTracker {
    const val RATE = 22050
    private const val HOP = 256
    private const val WINDOW = 1024
    private const val BANDS = 36
    private const val FRAME_S = HOP.toFloat() / RATE
    private const val TIGHTNESS = 100f

    /** An onset shows up in the first window that reaches it; this puts it back where it is heard. */
    private const val SHIFT_S = (WINDOW / 2 + HOP) / 2f / RATE

    /** [pcm] is mono at [RATE]. Null when there is no beat to find. */
    fun track(pcm: FloatArray): BeatMap? {
        val onset = onsets(pcm)
        if (onset.size < 200 || onset.all { it == 0f }) return null
        val period = period(onset) ?: return null
        val frames = chain(onset, period)
        if (frames.size < 8) return null
        val beats = FloatArray(frames.size) { frames[it] * FRAME_S + SHIFT_S }
        return BeatMap(beats, FloatArray(beats.size) { loudness(pcm, beats[it]) })
    }

    private fun onsets(pcm: FloatArray): FloatArray {
        val count = ((pcm.size - WINDOW) / HOP).coerceAtLeast(0)
        val fft = Fft(WINDOW)
        val shape = FloatArray(WINDOW) { (0.5 - 0.5 * cos(2 * PI * it / WINDOW)).toFloat() }
        val edges = bandEdges()
        val re = FloatArray(WINDOW)
        val im = FloatArray(WINDOW)
        var before = FloatArray(BANDS)
        var now = FloatArray(BANDS)
        val out = FloatArray(count)
        for (f in 0 until count) {
            for (i in 0 until WINDOW) {
                re[i] = pcm[f * HOP + i] * shape[i]
                im[i] = 0f
            }
            fft.run(re, im)
            var rise = 0f
            for (b in 0 until BANDS) {
                var sum = 0f
                for (k in edges[b] until edges[b + 1]) sum += re[k] * re[k] + im[k] * im[k]
                now[b] = ln(1f + 100f * sqrt(sum / (edges[b + 1] - edges[b])))
                rise += (now[b] - before[b]).coerceAtLeast(0f)
            }
            if (f > 0) out[f] = rise
            before = now.also { now = before }
        }
        return level(out)
    }

    /** Band limits in bins, evenly spaced in pitch above the lowest few. */
    private fun bandEdges(): IntArray {
        val edges = IntArray(BANDS + 1)
        edges[0] = 1
        for (b in 1..BANDS) {
            val hz = 60f * 2f.pow(b * log2(8000f / 60f) / BANDS)
            edges[b] = (hz * WINDOW / RATE).roundToInt().coerceAtLeast(edges[b - 1] + 1)
        }
        return edges
    }

    /** Takes away the slow changes, so that quiet parts count as much as loud ones. */
    private fun level(x: FloatArray): FloatArray {
        val reach = (0.4f / FRAME_S).toInt()
        val sums = DoubleArray(x.size + 1)
        for (i in x.indices) sums[i + 1] = sums[i] + x[i]
        val out = FloatArray(x.size) { i ->
            val from = (i - reach).coerceAtLeast(0)
            val to = (i + reach + 1).coerceAtMost(x.size)
            (x[i] - (sums[to] - sums[from]) / (to - from)).toFloat().coerceAtLeast(0f)
        }
        val spread = sqrt(out.sumOf { (it * it).toDouble() } / out.size.coerceAtLeast(1)).toFloat()
        if (spread > 0f) for (i in out.indices) out[i] /= spread
        return out
    }

    /**
     * Frames per beat. A beat must also repeat over two beats and over a bar of four: syncopated music
     * repeats strongly every three quarters of a beat, but a bar does not. People tap near 120 a
     * minute, so that is preferred when several fit.
     */
    private fun period(onset: FloatArray): Float? {
        val slowest = (60f / 60 / FRAME_S).toInt()
        val fastest = (60f / 190 / FRAME_S).toInt()
        val fits = FloatArray(slowest * 4 + 4) { lag ->
            if (lag < fastest || lag >= onset.size) return@FloatArray 0f
            var sum = 0f
            for (i in lag until onset.size) sum += onset[i] * onset[i - lag]
            sum / (onset.size - lag)
        }
        fun peak(lag: Float): Float {
            val at = lag.roundToInt()
            return (-1..1).maxOf { fits[(at + it).coerceIn(0, fits.lastIndex)] }
        }
        fun score(lag: Int): Float {
            val exact = refine(fits, lag)
            val repeats = peak(exact) + peak(exact * 2) + 1.5f * peak(exact * 4)
            return repeats * exp(-0.5f * (log2(exact * FRAME_S / 0.5f) / 0.7f).pow(2))
        }
        val best = (fastest + 1 until slowest).filter { fits[it] >= fits[it - 1] && fits[it] >= fits[it + 1] }
            .maxByOrNull(::score) ?: return null
        if (fits[best] <= 0f) return null
        // The bar is four times as long, so it tells the beat four times as exactly.
        val rough = refine(fits, best) * 4
        val around = (-2..2).map { rough.roundToInt() + it }.filter { it in 1 until fits.lastIndex }
        val bar = around.maxByOrNull { fits[it] } ?: return rough / 4
        return if (fits[bar] >= fits[bar - 1] && fits[bar] >= fits[bar + 1]) refine(fits, bar) / 4 else rough / 4
    }

    /** Where between frames a peak really is. */
    private fun refine(x: FloatArray, at: Int): Float {
        val curve = x[at - 1] - 2 * x[at] + x[at + 1]
        return if (abs(curve) < 1e-9f) at.toFloat() else at + (0.5f * (x[at - 1] - x[at + 1]) / curve).coerceIn(-0.5f, 0.5f)
    }

    private fun chain(onset: FloatArray, period: Float): List<Int> {
        val score = FloatArray(onset.size)
        val from = IntArray(onset.size) { -1 }
        val near = (period / 2).toInt()
        val far = (period * 2).toInt()
        // How badly a gap of so many frames fits the tempo.
        val cost = FloatArray(far + 1) { if (it == 0) 0f else TIGHTNESS * ln(it / period).pow(2) }
        for (i in onset.indices) {
            var best = 0f
            for (gap in near..minOf(far, i)) {
                val s = score[i - gap] - cost[gap]
                if (s > best) {
                    best = s
                    from[i] = i - gap
                }
            }
            score[i] = onset[i] + best
        }
        val end = (score.size - far).coerceAtLeast(0)
        var at = (end until score.size).maxByOrNull { score[it] } ?: return emptyList()
        val out = ArrayDeque<Int>()
        while (at >= 0) {
            out.addFirst(at)
            at = from[at]
        }
        // Beats in the silence before the music and after it are guesses.
        while (out.size > 1 && onset[out.first()] < 0.1f) out.removeFirst()
        while (out.size > 1 && onset[out.last()] < 0.1f) out.removeLast()
        return out
    }

    private fun loudness(pcm: FloatArray, at: Float): Float {
        val start = (at * RATE).toInt().coerceIn(0, pcm.size)
        val end = (start + RATE / 4).coerceAtMost(pcm.size)
        if (end <= start) return 0f
        var sum = 0.0
        for (i in start until end) sum += pcm[i] * pcm[i]
        return sqrt(sum / (end - start)).toFloat()
    }
}
