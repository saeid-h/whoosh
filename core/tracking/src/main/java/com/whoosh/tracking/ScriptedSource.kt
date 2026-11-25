package com.whoosh.tracking

import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Stage
import com.whoosh.game.Tracked
import com.whoosh.game.Vec2
import kotlin.math.PI
import kotlin.math.sin

/** Pretend players who swing their arms, so that a build can be tried with nobody in the room. */
class ScriptedSource(private val people: Int) : TrackingSource {
    private val thread = HandlerThread("whoosh-script")
    private val lock = PlayerLock(people)
    private var lastNs = 0L

    override fun start(onSeen: (Seen) -> Unit) {
        thread.start()
        val handler = Handler(thread.looper)
        val framing = Framing.widest(4f / 3)
        handler.post(object : Runnable {
            override fun run() {
                val now = SystemClock.elapsedRealtimeNanos()
                val dt = if (lastNs == 0L) 0f else (now - lastNs) / 1e9f
                lastNs = now
                val bodies = List(people) { body(it, now / 1e9) }
                onSeen(Seen(null, framing, Tracked(now, lock.update(bodies, dt))))
                handler.postDelayed(this, STEP_MS)
            }
        })
    }

    override fun stop() {
        thread.quitSafely()
        thread.join(500)
    }

    private fun body(who: Int, t: Double): Body {
        val size = if (who == 0) 0.17f else 0.24f
        val x = Stage.WIDTH * (who + 1) / (people + 1)
        val y = if (who == 0) 0.55f else 0.42f
        val swing = sin(t * 2 * PI * 0.5 + who).toFloat()
        val other = sin(t * 2 * PI * 0.35 + 2 + who).toFloat()
        val points = MutableList(Joint.COUNT) { Point(Vec2(x, y - size * 0.8f), 1f) }
        fun put(joint: Int, dx: Float, dy: Float) {
            points[joint] = Point(Vec2(x + dx * size, y + dy * size), 1f)
        }
        put(Joint.LEFT_EAR, -0.3f, -0.85f); put(Joint.RIGHT_EAR, 0.3f, -0.85f)
        put(Joint.LEFT_SHOULDER, -0.5f, 0f); put(Joint.RIGHT_SHOULDER, 0.5f, 0f)
        put(Joint.LEFT_HIP, -0.35f, 1.45f); put(Joint.RIGHT_HIP, 0.35f, 1.45f)
        put(Joint.LEFT_KNEE, -0.4f, 2.4f); put(Joint.RIGHT_KNEE, 0.4f, 2.4f)
        put(Joint.LEFT_ANKLE, -0.4f, 3.3f); put(Joint.RIGHT_ANKLE, 0.4f, 3.3f)
        arm(::put, -1f, swing, Joint.LEFT_ELBOW, Joint.LEFT_WRIST, Joint.LEFT_INDEX, Joint.LEFT_PINKY)
        arm(::put, 1f, other, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST, Joint.RIGHT_INDEX, Joint.RIGHT_PINKY)
        return Body(points)
    }

    private fun arm(
        put: (Int, Float, Float) -> Unit,
        side: Float,
        lift: Float,
        elbow: Int,
        wrist: Int,
        index: Int,
        pinky: Int,
    ) {
        val out = 1f - 0.45f * lift * lift
        put(elbow, side * (0.5f + 0.5f * out), 0.1f - 0.6f * lift)
        put(wrist, side * (0.5f + 0.95f * out), 0.1f - 1.3f * lift)
        put(index, side * (0.5f + 1.1f * out), 0.1f - 1.5f * lift)
        put(pinky, side * (0.55f + 1.1f * out), 0.1f - 1.45f * lift)
    }

    private companion object {
        const val STEP_MS = 25L
    }
}
