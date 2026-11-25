package com.whoosh.tracking

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Tracked
import com.whoosh.render.CutOut
import com.whoosh.render.Egl
import com.whoosh.render.Picture
import com.whoosh.render.PictureMap
import com.whoosh.render.PictureTextures
import com.whoosh.render.SmallCopy
import com.whoosh.render.Timings
import java.util.concurrent.Callable
import java.util.concurrent.Executors

data class CameraSetup(
    val facing: Facing,
    val people: Int,
    val displayRotation: Int,
    /** Also find where exactly the players are, for what is drawn behind them. */
    val cutOut: Boolean,
)

/**
 * Camera to locked players, all on one thread: take the newest picture, find the bodies in it, hand
 * both on. Pictures that arrive meanwhile are dropped, so the delay never builds up.
 */
class CameraSource(
    private val context: Context,
    private val setup: CameraSetup,
    private val onError: (String) -> Unit,
) : TrackingSource {
    private val thread = HandlerThread("whoosh-track", Process.THREAD_PRIORITY_URGENT_DISPLAY)
    private lateinit var handler: Handler
    private var onSeen: (Seen) -> Unit = {}
    private var egl: Egl? = null
    private var textures: PictureTextures? = null
    private var seekers = emptyList<Seeker>()
    private val helper = Executors.newSingleThreadExecutor()
    private var feed: CameraFeed? = null
    val pace = Pace()
    private val lock = PlayerLock(setup.people)
    private var lastNs = 0L
    @Volatile private var framing = Framing.widest(ASPECT)
    @Volatile private var reframe = false
    private var cutOut = setup.cutOut

    /**
     * Milliseconds from a picture being ready to its bodies being known, by how many people the model
     * found. An empty room is much cheaper than two people, so mixing them would flatter the number.
     */
    val trackMs = List(setup.people + 1) { Timings() }

    @Volatile var playersSeen = 0
        private set

    /** Milliseconds between pictures handed on. */
    val gapMs = Timings()

    val gain: Int get() = feed?.gain ?: 0
    val dark: Boolean get() = feed?.dark == true
    val cameraFps: Int get() = feed?.fps ?: 0

    override fun start(onSeen: (Seen) -> Unit) {
        this.onSeen = onSeen
        thread.start()
        handler = Handler(thread.looper)
        handler.post {
            try {
                val gl = Egl(samples = 0).also { egl = it }
                val tex = PictureTextures(gl.display).also { textures = it }
                seekers = framing.zones(setup.people).map { zone ->
                    val width = (COPY_HEIGHT * zone.width * ASPECT / zone.height).toInt()
                    Seeker(SmallCopy(width, COPY_HEIGHT, tex), PoseEngine(context, cutOut))
                }
                feed = CameraFeed(context, handler, ::onPicture, onError).also {
                    it.start(setup.facing, setup.displayRotation)
                }
            } catch (e: RuntimeException) {
                Log.e(TAG, "start", e)
                onError("tracking: ${e.message}")
            }
        }
    }

    /** Frames the players again at their next picture, then leaves the crop alone. */
    fun frameAgain() {
        reframe = true
    }

    override fun stop() {
        handler.post {
            onSeen = {}
            feed?.stop()
            seekers.forEach { it.engine.close() }
            seekers = emptyList()
            textures?.release()
            egl?.release()
            egl = null
        }
        thread.quitSafely()
        thread.join(STOP_MS)
        helper.shutdown()
    }

    private fun onPicture() {
        val picture = feed?.take() ?: return
        try {
            handle(picture)
        } catch (e: RuntimeException) {
            picture.close()
            Log.e(TAG, "picture", e)
            onError("tracking: ${e.message}")
        }
    }

    private fun handle(picture: Picture) {
        if (seekers.isEmpty()) return picture.close()
        if (lastNs != 0L && !pace.due(picture.timeNs - lastNs)) return picture.close()
        // Not taken back: a cape that comes and goes would be worse than none.
        if (pace.hot) cutOut = false
        for (seeker in seekers) if (seeker.engine.cutOut && !cutOut) seeker.renew(PoseEngine(context))
        val began = SystemClock.elapsedRealtimeNanos()
        val view = framing
        val bodies = find(picture, view)
        trackMs[bodies.size.coerceAtMost(setup.people)].add((SystemClock.elapsedRealtimeNanos() - began) / 1e6f)
        val dt = if (lastNs == 0L) 0f else (picture.timeNs - lastNs) / 1e9f
        if (lastNs != 0L) gapMs.add(dt * 1000)
        lastNs = picture.timeNs
        val players = lock.update(bodies, dt.coerceIn(0f, 0.25f))
        playersSeen = players.size
        pace.update(dt, players.size)
        feed?.limit(pace.wanted)
        if (reframe && players.size == setup.people) {
            reframe = false
            framing = frame(players, view)
        }
        onSeen(Seen(picture, view, Tracked(picture.timeNs, players), cutOuts(view)))
    }

    /** One small copy and one search per player; the searches run side by side. */
    private fun find(picture: Picture, view: Framing): List<Body> {
        val zones = view.zones(setup.people)
        seekers.zip(zones).forEach { (seeker, zone) ->
            seeker.copy.take(
                picture,
                PictureMap.of(
                    picture.rotation, zone.left, zone.top, zone.width, zone.height, mirror = false,
                ),
            )
        }
        fun search(i: Int): Body? {
            val copy = seekers[i].copy
            val zone = zones[i]
            return seekers[i].engine.find(copy.pixels, copy.width, copy.height, picture.timeNs) { x, y ->
                view.toStage(zone.left + x * zone.width, zone.top + y * zone.height)
            }
        }
        val second = if (seekers.size > 1) helper.submit(Callable { search(1) }) else null
        val first = search(0)
        return listOfNotNull(first, second?.get())
    }

    private fun cutOuts(view: Framing): List<CutOut> =
        seekers.zip(view.zones(setup.people)).mapNotNull { (seeker, zone) ->
            val mask = seeker.engine.mask ?: return@mapNotNull null
            CutOut(
                seeker.copy.width, seeker.copy.height, mask,
                view.toStage(zone.left, zone.top),
                view.toStage(zone.left + zone.width, zone.top + zone.height),
            )
        }

    private class Seeker(val copy: SmallCopy, engine: PoseEngine) {
        var engine = engine
            private set

        fun renew(next: PoseEngine) {
            engine.close()
            engine = next
        }
    }

    private fun frame(players: List<Player>, view: Framing): Framing {
        fun cameraY(stageY: Float) = view.top + stageY * view.height
        return Framing.around(
            ASPECT,
            players.map { cameraY(it.body[Joint.NOSE].at.y - it.body.scale * HEAD) },
            // Stage units are heights of the cropped picture; as a fraction of the camera's width:
            players.map { it.body.scale * view.height / ASPECT },
        )
    }

    private companion object {
        const val TAG = "Whoosh.Track"
        const val ASPECT = CameraFeed.WIDTH.toFloat() / CameraFeed.HEIGHT
        const val COPY_HEIGHT = 360
        const val HEAD = 0.5f
        const val STOP_MS = 1500L
    }
}
