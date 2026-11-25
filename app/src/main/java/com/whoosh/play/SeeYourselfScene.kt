package com.whoosh.play

import android.graphics.Typeface
import android.opengl.GLES30
import android.os.SystemClock
import android.util.Log
import com.whoosh.game.ClapDetector
import com.whoosh.game.Hand
import com.whoosh.game.Joint
import com.whoosh.game.LagMeter
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.SlashDetector
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.render.ComicPass
import com.whoosh.render.Egl
import com.whoosh.render.GlScene
import com.whoosh.render.Painter
import com.whoosh.render.PictureMap
import com.whoosh.render.PictureTextures
import com.whoosh.render.TextPainter
import com.whoosh.render.Timings
import com.whoosh.tracking.Seen
import com.whoosh.ui.Tokens
import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

/** Players in the comic, with a ribbon and a swing counter on each hand; also the delay test. */
class SeeYourselfScene(
    private val face: Typeface,
    private val beep: () -> Unit,
    private val onLag: (LagMeter.Result?) -> Unit,
    private val stats: () -> String,
) : GlScene {
    private class Swing {
        val detector = SlashDetector(minSpeed = KID_SPEED)
        val trail = ArrayDeque<Pair<Long, Vec2>>()
        var count = 0
    }

    private lateinit var textures: PictureTextures
    private lateinit var comic: ComicPass
    private lateinit var painter: Painter
    private lateinit var text: TextPainter

    private val incoming = AtomicReference<Seen?>()
    private var shown: Seen? = null
    // The GPU may still be reading the last pictures; they go back to the camera a little later.
    private val retired = ArrayDeque<Seen>()
    private val swings = HashMap<Pair<Int, Side>, Swing>()

    private val gaps = Timings()
    private var lastFrameNs = 0L
    private var lastLogNs = 0L

    private var lag: LagRun? = null
    private val clap = ClapDetector()

    @Volatile var colour = 1f
    @Volatile var showStats = true

    fun offer(seen: Seen) {
        incoming.getAndSet(seen)?.picture?.close()
    }

    fun startLagTest() {
        lag = LagRun(SystemClock.elapsedRealtimeNanos())
    }

    fun resetCounts() = swings.values.forEach { it.count = 0 }

    fun slowFrames(): Float = gaps.share(SLOW_MS)

    override fun create(egl: Egl) {
        textures = PictureTextures(egl.display)
        comic = ComicPass(textures)
        painter = Painter()
        text = TextPainter(painter, face)
    }

    override fun draw(width: Int, height: Int, frameTimeNs: Long) {
        if (lastFrameNs != 0L) gaps.add((frameTimeNs - lastFrameNs) / 1e6f)
        lastFrameNs = frameTimeNs
        incoming.getAndSet(null)?.let(::advance)

        GLES30.glViewport(0, 0, width, height)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val seen = shown
        val view = seen?.framing
        val map =
            if (seen?.picture == null || view == null) PictureMap.of(0, 0f, 0f, 1f, 1f, mirror = true)
            else PictureMap.of(
                seen.picture!!.rotation, view.left, view.top, view.width, view.height, mirror = true,
            )
        comic.draw(seen?.picture, map, width, height, colour)
        seen?.tracked?.players?.forEach { drawPlayer(it, seen.picture == null) }
        lag?.let(::drawLag)
        if (showStats) {
            text.draw(stats(), Vec2(0.03f, 0.96f), 0.045f, Tokens.PAPER, Tokens.INK, align = 0f)
        }
        painter.flush()
        log(frameTimeNs)
    }

    override fun release() {
        incoming.getAndSet(null)?.picture?.close()
        shown?.picture?.close()
        retired.forEach { it.picture?.close() }
        retired.clear()
        shown = null
        textures.release()
    }

    private fun advance(seen: Seen) {
        shown?.let { retired.addLast(it) }
        while (retired.size > KEEP) retired.removeFirst().picture?.close()
        shown = seen
        val time = seen.tracked.timeNs
        for (player in seen.tracked.players) for (side in Side.entries) {
            val hand = if (side == Side.LEFT) player.left else player.right
            val swing = swings.getOrPut(player.slot to side) { Swing() }
            if (swing.detector.update(hand, player.body.scale)) swing.count++
            follow(swing, hand, time)
        }
        val first = seen.tracked.players.firstOrNull()
        clap.update(first, time)?.let { lag?.meter?.clap(it) }
    }

    private fun follow(swing: Swing, hand: Hand?, time: Long) {
        if (hand != null) swing.trail.addLast(time to hand.at)
        while (swing.trail.isNotEmpty() && time - swing.trail.first().first > TRAIL_NS) {
            swing.trail.removeFirst()
        }
    }

    private fun drawPlayer(player: Player, figure: Boolean) {
        val colour = if (player.slot == 0) Tokens.P1 else Tokens.P2
        if (figure) drawFigure(player, colour)
        for (side in Side.entries) {
            val swing = swings[player.slot to side] ?: continue
            val tint = if (side == Side.LEFT) Tokens.LEFT else Tokens.RIGHT
            val size = player.body.scale
            val points = swing.trail.map { it.second }
            points.zipWithNext().forEachIndexed { i, (a, b) ->
                val grow = (i + 1f) / points.size
                painter.line(a, b, size * 0.34f * i / points.size, Tokens.INK, size * 0.34f * grow)
            }
            points.zipWithNext().forEachIndexed { i, (a, b) ->
                val grow = (i + 1f) / points.size
                painter.line(a, b, size * 0.24f * i / points.size, tint, size * 0.24f * grow)
            }
            val hand = (if (side == Side.LEFT) player.left else player.right) ?: continue
            if (side == Side.LEFT) {
                painter.disc(hand.at, size * 0.24f, Tokens.INK)
                painter.disc(hand.at, size * 0.18f, tint)
            } else {
                painter.diamond(hand.at, size * 0.32f, Tokens.INK)
                painter.diamond(hand.at, size * 0.23f, tint)
            }
            text.draw(
                swing.count.toString(), hand.at - Vec2(0f, size * 0.55f), size * 0.5f,
                Tokens.PAPER, Tokens.INK,
            )
        }
    }

    private fun drawFigure(player: Player, colour: Int) {
        val body = player.body
        val size = body.scale
        for ((width, tint) in listOf(0.34f to Tokens.INK, 0.26f to colour)) {
            for ((a, b) in BONES) painter.stick(body[a].at, body[b].at, size * width, tint)
            painter.disc(body[Joint.NOSE].at, size * (0.25f + width / 2), tint)
        }
    }

    private fun drawLag(run: LagRun) {
        val now = SystemClock.elapsedRealtimeNanos()
        val since = (now - run.startNs) / 1e9
        val beat = since.toInt()
        if (beat != run.lastBeat && beat in 1..LAG_BEATS) {
            run.lastBeat = beat
            beep()
        }
        val into = since - beat
        val middle = Vec2(Stage.WIDTH / 2, 0.3f)
        painter.disc(middle, 0.17f, Tokens.INK)
        painter.disc(middle, if (beat >= 1 && into < 0.12) 0.16f else 0.05f, Tokens.RIGHT)
        if (since > LAG_BEATS + 1.5) {
            lag = null
            val result = run.meter.result()
            Log.i(TAG, "lag $result")
            onLag(result)
        }
    }

    private class LagRun(val startNs: Long) {
        var lastBeat = 0
        // The first beats are for getting into the rhythm.
        val meter = LagMeter(List(LAG_BEATS - WARM_UP) { startNs + (it + 1 + WARM_UP) * 1_000_000_000L })
    }

    private fun log(now: Long) {
        if (now - lastLogNs < LOG_NS) return
        lastLogNs = now
        Log.i(
            TAG,
            String.format(
                Locale.ROOT, "draw avg %.1f ms, p99 %.1f, over 20 ms %.2f%% | %s",
                gaps.average(), gaps.percentile(0.99f), gaps.share(SLOW_MS) * 100, stats(),
            ),
        )
    }

    private companion object {
        const val TAG = "Whoosh.Perf"
        const val KID_SPEED = 1.5f
        const val KEEP = 2
        const val TRAIL_NS = 220_000_000L
        const val LOG_NS = 2_000_000_000L
        const val SLOW_MS = 20f
        const val LAG_BEATS = 14
        const val WARM_UP = 4
        val BONES = listOf(
            Joint.LEFT_SHOULDER to Joint.RIGHT_SHOULDER,
            Joint.LEFT_SHOULDER to Joint.LEFT_ELBOW, Joint.LEFT_ELBOW to Joint.LEFT_WRIST,
            Joint.RIGHT_SHOULDER to Joint.RIGHT_ELBOW, Joint.RIGHT_ELBOW to Joint.RIGHT_WRIST,
            Joint.LEFT_SHOULDER to Joint.LEFT_HIP, Joint.RIGHT_SHOULDER to Joint.RIGHT_HIP,
            Joint.LEFT_HIP to Joint.RIGHT_HIP,
            Joint.LEFT_HIP to Joint.LEFT_KNEE, Joint.LEFT_KNEE to Joint.LEFT_ANKLE,
            Joint.RIGHT_HIP to Joint.RIGHT_KNEE, Joint.RIGHT_KNEE to Joint.RIGHT_ANKLE,
        )
    }
}
