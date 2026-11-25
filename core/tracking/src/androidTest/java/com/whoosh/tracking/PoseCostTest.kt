package com.whoosh.tracking

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Vec2
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * What finding people costs on this phone, without anybody in the room. Needs a photo of one standing
 * person, pushed by hand so that none is kept in the repository:
 * `adb push person.jpg /data/local/tmp/whoosh-person.jpg`
 */
class PoseCostTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun photo(): Bitmap {
        val file = File("/data/local/tmp/whoosh-person.jpg")
        assumeTrue("no photo pushed", file.canRead())
        return BitmapFactory.decodeFile(file.path)
    }

    /** One player's side of the picture, the person moved a little so that tracking has work to do. */
    private fun side(photo: Bitmap, shift: Int): ByteBuffer {
        val made = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val fit = minOf(WIDTH * 0.9f / photo.width, HEIGHT * 0.9f / photo.height)
        val w = (photo.width * fit).toInt()
        val h = (photo.height * fit).toInt()
        val left = (WIDTH - w) / 2 + shift
        Canvas(made).apply {
            drawColor(Color.LTGRAY)
            drawBitmap(photo, null, Rect(left, (HEIGHT - h) / 2, left + w, (HEIGHT + h) / 2), null)
        }
        return ByteBuffer.allocateDirect(WIDTH * HEIGHT * 4).also(made::copyPixelsToBuffer)
    }

    @Test
    fun onePersonPerSide() = cost(cutOut = false)

    @Test
    fun onePersonPerSideWithCutOuts() = cost(cutOut = true)

    private fun cost(cutOut: Boolean) {
        val photo = photo()
        val frames = List(12) { side(photo, if (it < 6) it * 2 else (11 - it) * 2) }
        val helper = Executors.newSingleThreadExecutor()
        val engines = List(2) { PoseEngine(context, cutOut) }
        val costs = mutableListOf<Float>()
        var found = 0
        var body: Body? = null
        for (i in 0 until ROUNDS) {
            val frame = frames[i % frames.size]
            val began = SystemClock.elapsedRealtimeNanos()
            val timeNs = began
            // The second search reads the same bytes, so it needs a view of its own.
            val second = helper.submit(Callable { find(engines[1], frame.duplicate(), timeNs) })
            body = find(engines[0], frame, timeNs)
            found += listOfNotNull(body, second.get()).size
            costs += (SystemClock.elapsedRealtimeNanos() - began) / 1e6f
            // Pictures come 60 times a second, and the pause lets clocks behave as in a game.
            Thread.sleep((16 - costs.last().toLong()).coerceAtLeast(0))
        }
        if (cutOut) fits(checkNotNull(engines[0].mask), checkNotNull(body))
        engines.forEach { it.close() }
        val sorted = costs.drop(WARM_UP).sorted()
        val p50 = sorted[sorted.size / 2]
        val p95 = sorted[(sorted.size * 0.95).toInt()]
        Log.i("Whoosh.Cost", "cut out $cutOut, two people p50 $p50 p95 $p95 ms, found $found of ${ROUNDS * 2}")
        assertTrue("found only $found", found > ROUNDS * 2 * 0.95)
        assertTrue("p95 $p95 ms", p95 <= 33f)
        val nose = checkNotNull(body)[Joint.NOSE].at
        assertTrue("head above hips", nose.y < body.hips.y)
        helper.shutdown()
    }

    /** The mask is the right way up: it covers the body's points and not the picture's corners. */
    private fun fits(mask: ByteBuffer, body: Body) {
        fun at(x: Float, y: Float) = mask.get(((y * (HEIGHT - 1)).toInt() * WIDTH + (x * (WIDTH - 1)).toInt()) * 4).toInt() and 255
        for (joint in listOf(Joint.NOSE, Joint.LEFT_SHOULDER, Joint.RIGHT_SHOULDER, Joint.LEFT_HIP, Joint.LEFT_WRIST)) {
            val point = body[joint].at
            assertTrue("joint $joint ${at(point.x, point.y)}", at(point.x, point.y) > 128)
        }
        for (x in listOf(0.02f, 0.98f)) for (y in listOf(0.02f, 0.5f)) assertTrue("$x $y", at(x, y) < 64)
    }

    private fun find(engine: PoseEngine, frame: ByteBuffer, timeNs: Long) =
        engine.find(frame, WIDTH, HEIGHT, timeNs) { x, y -> Vec2(x, y) }

    private companion object {
        const val WIDTH = 358
        const val HEIGHT = 360
        const val ROUNDS = 300
        const val WARM_UP = 30
    }
}
