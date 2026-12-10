package com.whoosh.tracking

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.whoosh.game.Joint
import com.whoosh.game.Vec2
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * What tracking that follows people would cost, measured before it is built (milestone 9): a slow search
 * of the whole picture for everyone, and one small search per player around where that player was. Needs
 * the same photo as [PoseCostTest]. Results go to the log under `Whoosh.Cost`.
 */
class FollowCostTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /**
     * The whole photo, background and all. Cut down to only the person, the model found nobody at any
     * size; why is not known.
     */
    private fun photo(): Bitmap {
        val file = File("/data/local/tmp/whoosh-person.jpg")
        assumeTrue("no photo pushed", file.canRead())
        return BitmapFactory.decodeFile(file.path)
    }

    /** [count] copies of the person side by side, moved a little by [shift]. */
    private fun picture(photo: Bitmap, width: Int, height: Int, count: Int, shift: Int): ByteBuffer {
        val made = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val slot = width / count
        val fit = minOf(slot * 0.9f / photo.width, height * 0.85f / photo.height)
        val w = (photo.width * fit).toInt()
        val h = (photo.height * fit).toInt()
        Canvas(made).apply {
            drawColor(Color.LTGRAY)
            repeat(count) { i ->
                val left = i * slot + (slot - w) / 2 + shift
                drawBitmap(photo, null, Rect(left, (height - h) / 2, left + w, (height + h) / 2), null)
            }
        }
        return ByteBuffer.allocateDirect(width * height * 4).also(made::copyPixelsToBuffer)
    }

    private fun moving(photo: Bitmap, width: Int, height: Int, count: Int) =
        List(12) { picture(photo, width, height, count, if (it < 6) it * 2 else (11 - it) * 2) }

    /**
     * The wide picture as overlapping squares. Given the whole 16:9 picture the model squeezes it square
     * and finds nobody, whether it looks for one person or four.
     */
    private fun tiles(frame: ByteBuffer): List<ByteBuffer> = TILES.map { left ->
        val out = ByteBuffer.allocateDirect(TALL * TALL * 4)
        for (row in 0 until TALL) {
            val line = frame.duplicate()
            line.position((row * WIDE + left) * 4)
            line.limit(line.position() + TALL * 4)
            out.put(line)
        }
        out.rewind()
        out
    }

    /** Everyone in the picture, once each: a person in the overlap of two squares is found twice. */
    private fun look(engines: List<PoseEngine>, tiles: List<ByteBuffer>, timeNs: Long): List<Vec2> {
        val noses = tiles.indices.flatMap { i ->
            engines[i].findAll(tiles[i], TALL, TALL, timeNs) { x, y -> Vec2((TILES[i] + x * TALL) / WIDE, y) }
                .map { it[Joint.NOSE].at }
        }
        return noses.fold(emptyList()) { kept, nose -> if (kept.any { (it - nose).length < SAME }) kept else kept + nose }
    }

    // A search keeps track of its picture from one call to the next, so each square has its own.
    private fun finders() = List(TILES.size) { PoseEngine(context, people = MAX_PEOPLE) }

    @Test
    fun finderOverSquares() {
        val photo = photo()
        val engines = finders()
        for (count in listOf(1, 2, 4)) {
            val frames = moving(photo, WIDE, TALL, count).map(::tiles)
            val costs = mutableListOf<Float>()
            var found = 0
            repeat(FINDER_ROUNDS) { i ->
                val began = SystemClock.elapsedRealtimeNanos()
                found += look(engines, frames[i % frames.size], began).size
                costs += (SystemClock.elapsedRealtimeNanos() - began) / 1e6f
                // The finder runs a few times a second, not at the camera's pace.
                Thread.sleep(FINDER_GAP_MS)
            }
            report("finder over ${TILES.size} squares, $count in the picture", costs, found, FINDER_ROUNDS * count)
            // Four copies of the photo make each person a third of the picture's height, smaller than
            // four real players; only the cost counts there.
            if (count == 1) assertTrue("found nobody", found > 0)
        }
        engines.forEach { it.close() }
    }

    @Test
    fun oneFollowerPerPlayer() {
        val photo = photo()
        val crop = moving(photo, CROP, CROP, 1)
        for (count in listOf(1, 2, 4)) {
            val costs = follow(count, crop, finder = null)
            report("followers, $count side by side", costs.first, costs.second, FOLLOW_ROUNDS * count)
        }
    }

    @Test
    fun followersWhileTheFinderLooks() {
        val photo = photo()
        val crop = moving(photo, CROP, CROP, 1)
        for (count in listOf(1, 2, 4)) {
            val whole = moving(photo, WIDE, TALL, count).map(::tiles)
            val costs = follow(count, crop, finder = whole)
            report("followers + finder, $count players", costs.first, costs.second, FOLLOW_ROUNDS * count)
        }
    }

    /** Milliseconds per picture for [count] followers at 60 pictures a second, and how many were found. */
    private fun follow(count: Int, crop: List<ByteBuffer>, finder: List<List<ByteBuffer>>?): Pair<List<Float>, Int> {
        val engines = List(count) { PoseEngine(context) }
        val helpers = Executors.newFixedThreadPool(count)
        val looker = Executors.newSingleThreadExecutor()
        val search = finder?.let { finders() }
        var looking: Future<*>? = null
        var looks = 0
        val costs = mutableListOf<Float>()
        var found = 0
        for (i in 0 until FOLLOW_ROUNDS) {
            val began = SystemClock.elapsedRealtimeNanos()
            if (search != null && finder != null && i % FINDER_EVERY == 0 && looking?.isDone != false) {
                val frame = finder[i % finder.size]
                looks++
                looking = looker.submit { look(search, frame, began) }
            }
            val frame = crop[i % crop.size]
            // Each search reads the same bytes, so each needs a view of its own.
            val jobs = engines.map { engine ->
                helpers.submit(Callable { engine.find(frame.duplicate(), CROP, CROP, began) { x, y -> Vec2(x, y) } })
            }
            found += jobs.count { it.get() != null }
            costs += (SystemClock.elapsedRealtimeNanos() - began) / 1e6f
            Thread.sleep((16 - costs.last().toLong()).coerceAtLeast(0))
        }
        looking?.get()
        if (search != null) Log.i(TAG, "the finder looked $looks times")
        engines.forEach { it.close() }
        search?.forEach { it.close() }
        helpers.shutdown()
        looker.shutdown()
        return costs to found
    }

    private fun report(what: String, costs: List<Float>, found: Int, of: Int) {
        val sorted = costs.drop(WARM_UP.coerceAtMost(costs.size / 4)).sorted()
        val p50 = sorted[sorted.size / 2]
        val p95 = sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.size - 1)]
        Log.i(TAG, String.format(Locale.ROOT, "%s: p50 %.1f ms, p95 %.1f ms, found %d of %d", what, p50, p95, found, of))
    }

    private companion object {
        const val TAG = "Whoosh.Cost"
        const val MAX_PEOPLE = 4

        /** The whole 16:9 picture, as the camera's small copy would be. */
        const val WIDE = 640
        const val TALL = 360

        /** Left edges of three overlapping squares across it. */
        val TILES = listOf(0, (WIDE - TALL) / 2, WIDE - TALL)

        /** Noses this close, as a share of the picture, are one person. */
        const val SAME = 0.05f

        /** Around one player: the model looks at 256 by 256 anyway. */
        const val CROP = 256

        const val FINDER_ROUNDS = 60
        const val FINDER_GAP_MS = 200L
        const val FINDER_EVERY = 15
        const val FOLLOW_ROUNDS = 300
        const val WARM_UP = 30
    }
}
