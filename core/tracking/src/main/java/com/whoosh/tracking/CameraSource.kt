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
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

data class CameraSetup(
    val facing: Facing,
    val people: Int,
    val displayRotation: Int,
    /** Also find where exactly the players are, for what is drawn behind them. */
    val cutOut: Boolean,
)

/**
 * Camera to locked players, all on one thread: take the newest picture, follow each player in it, hand
 * both on. Pictures that arrive meanwhile are dropped, so the delay never builds up. While somebody is
 * missing, a slower search of the whole picture runs beside it (ADR 0012).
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
    private var followers = emptyList<Seeker>()
    private var finders = emptyList<Seeker>()
    private val helpers = Executors.newFixedThreadPool(maxOf(1, setup.people - 1))
    private val looker = Executors.newSingleThreadExecutor()
    private var looking: Future<Pair<Framing, List<Body>>>? = null
    private var lastLookNs = 0L
    private var feed: CameraFeed? = null
    val pace = Pace()
    private val lock = PlayerLock(setup.people)
    private var lastNs = 0L
    @Volatile private var framing = Framing.widest(ASPECT)
    @Volatile private var reframe = false
    private var cutOut = setup.cutOut

    /** The view the last bodies were placed in, and where each follower looked. */
    private var lastView = framing
    private var crops = List<Framing?>(setup.people) { null }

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
                followers = List(setup.people) { Seeker(SmallCopy(COPY, COPY, tex), PoseEngine(context, cutOut)) }
                // Room for one more than the players, so that a bystander does not hide one of them.
                val most = (setup.people + 1).coerceAtMost(MOST_FOUND)
                finders = framing.squares(ASPECT).map {
                    Seeker(SmallCopy(COPY, COPY, tex), PoseEngine(context, people = most))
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
            // The search may still be using its models.
            try {
                looking?.get(STOP_MS, TimeUnit.MILLISECONDS)
            } catch (e: Exception) {
                Log.w(TAG, "search at stop", e)
            }
            (followers + finders).forEach { it.engine.close() }
            followers = emptyList()
            finders = emptyList()
            textures?.release()
            egl?.release()
            egl = null
        }
        thread.quitSafely()
        thread.join(STOP_MS)
        helpers.shutdown()
        looker.shutdown()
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
        if (followers.isEmpty()) return picture.close()
        if (lastNs != 0L && !pace.due(picture.timeNs - lastNs)) return picture.close()
        // Not taken back: a cape that comes and goes would be worse than none.
        if (pace.hot) cutOut = false
        for (seeker in followers) if (seeker.engine.cutOut && !cutOut) seeker.renew(PoseEngine(context))
        val began = SystemClock.elapsedRealtimeNanos()
        val view = framing
        val followed = follow(picture, view)
        trackMs[followed.count { it != null }].add((SystemClock.elapsedRealtimeNanos() - began) / 1e6f)
        val found = collect(view)
        if (lock.searching) look(picture, view)
        val dt = if (lastNs == 0L) 0f else (picture.timeNs - lastNs) / 1e9f
        if (lastNs != 0L) gapMs.add(dt * 1000)
        lastNs = picture.timeNs
        val players = lock.update(followed, found, dt.coerceIn(0f, 0.25f))
        lastView = view
        playersSeen = players.size
        pace.update(dt, players.size)
        feed?.limit(pace.wanted)
        // A party is framed round whoever is there when it starts: it may never be complete.
        val framed = if (setup.people > 2) players.isNotEmpty() else players.size == setup.people
        if (reframe && framed) {
            reframe = false
            framing = frame(players, view)
        }
        onSeen(Seen(picture, view, Tracked(picture.timeNs, players), cutOuts(view)))
    }

    /**
     * One small copy around each player and one search in it; the searches run side by side. A player
     * nobody follows yet finds nothing.
     */
    private fun follow(picture: Picture, view: Framing): List<Body?> {
        // Around where each was, in the view they were seen in: a new framing must not move them.
        crops = List(setup.people) { i -> lock.last(i)?.let { lastView.follow(it, ASPECT) } }
        crops.forEachIndexed { i, crop ->
            val body = lock.last(i)
            if (crop == null || body == null) return@forEachIndexed
            val copy = followers[i].copy
            copy.take(picture, map(picture, crop))
            Blinkers.cover(copy.pixels, copy.width, copy.height, lastView.keep(body, crop, BLINKERS))
        }
        fun search(i: Int): Body? {
            val crop = crops[i] ?: return null
            val copy = followers[i].copy
            return followers[i].engine.find(copy.pixels, copy.width, copy.height, picture.timeNs) { x, y ->
                view.toStage(crop.left + x * crop.width, crop.top + y * crop.height)
            }
        }
        val others = (1 until setup.people).map { i -> helpers.submit(Callable { search(i) }) }
        return listOf(search(0)) + others.map { it.get() }
    }

    /** Starts a search of the whole picture, at most every [LOOK_NS], on a thread of its own. */
    private fun look(picture: Picture, view: Framing) {
        if (looking != null || picture.timeNs - lastLookNs < LOOK_NS) return
        lastLookNs = picture.timeNs
        val squares = view.squares(ASPECT)
        finders.zip(squares).forEach { (seeker, square) -> seeker.copy.take(picture, map(picture, square)) }
        val timeNs = picture.timeNs
        looking = looker.submit(Callable {
            view to finders.zip(squares).flatMap { (seeker, square) ->
                val copy = seeker.copy
                seeker.engine.findAll(copy.pixels, copy.width, copy.height, timeNs) { x, y ->
                    view.toStage(square.left + x * square.width, square.top + y * square.height)
                }
            }
        })
    }

    /** What the last search found, once it is done and only if the view has not moved since. */
    private fun collect(view: Framing): List<Body>? {
        val done = looking?.takeIf { it.isDone } ?: return null
        looking = null
        return try {
            val (seenIn, bodies) = done.get()
            bodies.takeIf { seenIn == view }
        } catch (e: ExecutionException) {
            Log.w(TAG, "search", e)
            null
        }
    }

    private fun map(picture: Picture, part: Framing) =
        PictureMap.of(picture.rotation, part.left, part.top, part.width, part.height, mirror = false)

    private fun cutOuts(view: Framing): List<CutOut> =
        followers.zip(crops).mapNotNull { (seeker, crop) ->
            if (crop == null) return@mapNotNull null
            val mask = seeker.engine.mask ?: return@mapNotNull null
            CutOut(
                seeker.copy.width, seeker.copy.height, mask,
                view.toStage(crop.left, crop.top),
                view.toStage(crop.left + crop.width, crop.top + crop.height),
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
        /** Side of each small copy: the model looks at 256 by 256 anyway. */
        const val COPY = 256
        const val MOST_FOUND = 4

        /** Shoulder widths a follower sees round where its player was: a swing of the arm, a step. */
        const val BLINKERS = 0.6f

        /** The whole picture is searched at most three times a second; each search takes about 70 ms. */
        const val LOOK_NS = 330_000_000L
        const val HEAD = 0.5f
        const val STOP_MS = 1500L
    }
}
