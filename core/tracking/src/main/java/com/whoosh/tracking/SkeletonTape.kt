package com.whoosh.tracking

import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Tracked
import com.whoosh.game.Vec2
import java.io.BufferedReader
import java.io.Writer
import java.util.Locale

/**
 * Body points and times as text, one picture per line: `timeNs|x,y,seen;...|...`. Never a picture and
 * never sound. Used in test builds to replay real movement.
 */
object SkeletonTape {
    class Entry(val timeNs: Long, val bodies: List<Body>)

    fun write(out: Writer, tracked: Tracked) {
        out.write(tracked.timeNs.toString())
        for (player in tracked.players) {
            out.write("|")
            out.write(
                player.body.points.joinToString(";") {
                    String.format(Locale.ROOT, "%.4f,%.4f,%.2f", it.at.x, it.at.y, it.seen)
                }
            )
        }
        out.write("\n")
    }

    fun read(input: BufferedReader): List<Entry> = input.lineSequence().filter { it.isNotBlank() }
        .map { line ->
            val parts = line.split("|")
            Entry(parts[0].toLong(), parts.drop(1).map(::body))
        }.toList()

    private fun body(text: String): Body {
        val points = text.split(";").map { point ->
            val (x, y, seen) = point.split(",").map { it.toFloat() }
            Point(Vec2(x, y), seen)
        }
        require(points.size == Joint.COUNT)
        return Body(points)
    }
}

/** Plays a tape in a loop at its own speed. */
class ReplaySource(private val tape: List<SkeletonTape.Entry>, people: Int) : TrackingSource {
    private val thread = HandlerThread("whoosh-replay")
    private val lock = PlayerLock(people)

    override fun start(onSeen: (Seen) -> Unit) {
        require(tape.size > 1) { "empty tape" }
        thread.start()
        val handler = Handler(thread.looper)
        val framing = Framing.widest(4f / 3)
        var i = 0
        handler.post(object : Runnable {
            override fun run() {
                val entry = tape[i]
                val next = tape[(i + 1) % tape.size]
                val gap = (next.timeNs - entry.timeNs).coerceIn(1_000_000L, 250_000_000L)
                val players = lock.update(entry.bodies, gap / 1e9f)
                onSeen(Seen(null, framing, Tracked(SystemClock.elapsedRealtimeNanos(), players)))
                i = (i + 1) % tape.size
                handler.postDelayed(this, gap / 1_000_000)
            }
        })
    }

    override fun stop() {
        thread.quitSafely()
        thread.join(500)
    }
}
