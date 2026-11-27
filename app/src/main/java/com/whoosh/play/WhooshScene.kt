package com.whoosh.play

import android.graphics.Typeface
import android.opengl.GLES30
import android.util.Log
import com.whoosh.audio.Mood
import com.whoosh.audio.SongDeck
import com.whoosh.audio.SongShelf
import com.whoosh.audio.Sounds
import com.whoosh.audio.Voice
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Vec2
import com.whoosh.render.ComicPass
import com.whoosh.render.Egl
import com.whoosh.render.GlScene
import com.whoosh.render.PaintMask
import com.whoosh.render.Painter
import com.whoosh.render.PictureMap
import com.whoosh.render.PictureTextures
import com.whoosh.render.TextPainter
import com.whoosh.render.Timings
import com.whoosh.render.ToonPass
import com.whoosh.tracking.Seen
import com.whoosh.ui.Capes
import com.whoosh.ui.Game
import com.whoosh.ui.Kit
import com.whoosh.ui.HeroFigure
import com.whoosh.ui.HeroGear
import com.whoosh.ui.Tokens
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicReference

/** What a screen may know and do. Used on the drawing thread. */
class Stagehand(
    val kit: Kit,
    val games: List<Game>,
    val title: (Int) -> String,
    val progress: Progress,
    val figure: HeroFigure,
    val comic: Comic,
    private val scene: WhooshScene,
) {
    /** Seconds since the app started drawing. */
    val now: Float get() = scene.clock

    /** The last choices, offered again as defaults until the app stops. */
    var lastPeople = 1
    var lastLevel = Level.KID

    fun go(next: Screen) = scene.show(next)

    /** Restarts the camera for this many players; the rear camera serves two. */
    fun setPeople(count: Int) = scene.onPeople(count)

    fun frameAgain() = scene.onFrame()

    /** Too little light for quick tracking. */
    fun dark() = scene.isDark()

    /** Null is silence. */
    fun music(mood: Mood?) = scene.onMusic(mood)
}

/**
 * Something on the stage that a touch chooses, as the phone remote shows it. [label] is a word or a
 * sign that tells it apart where the colour does not.
 */
data class Target(val at: Vec2, val radius: Float, val colour: Int, val label: String? = null)

/** One thing on the stage at a time. */
interface Screen {
    /** What a touch on the phone remote can choose now. */
    fun targets(): List<Target> = emptyList()

    /** Needs full-speed tracking. */
    val lively: Boolean get() = false

    /** How much of the camera picture is in colour. */
    val colour: Float get() = 1f

    fun enter(hand: Stagehand) = Unit

    /** [tap] is where the phone was touched since the last frame, in stage units. */
    fun update(hand: Stagehand, dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long, tap: Vec2?)

    fun draw(hand: Stagehand, players: List<Player>)

    fun leave() = Unit
}

/** The whole picture: the players in their comic, and the current [Screen] on top. */
class WhooshScene(
    private val face: Typeface,
    private val games: List<Game>,
    private val first: () -> Screen,
    private val title: (Int) -> String,
    private val words: List<String>,
    private val comicWords: List<String>,
    private val progress: Progress,
    private val sounds: Sounds,
    private val voice: Voice,
    private val shelf: SongShelf,
    private val deck: SongDeck,
    private val delayS: () -> Float,
    private val stats: () -> String,
    internal val onPeople: (Int) -> Unit,
    internal val onFrame: () -> Unit,
    internal val onMusic: (Mood?) -> Unit,
    internal val isDark: () -> Boolean,
    private val onLively: (Boolean) -> Unit,
    private val onTargets: (List<Target>) -> Unit,
) : GlScene {
    private lateinit var textures: PictureTextures
    private lateinit var comic: ComicPass
    private lateinit var hand: Stagehand
    private lateinit var gear: HeroGear
    private lateinit var capes: Capes

    private val incoming = AtomicReference<Seen?>()
    private val taps = ConcurrentLinkedQueue<Vec2>()
    private val wishes = ConcurrentLinkedQueue<Screen>()
    private var shown: Seen? = null
    // The GPU may still be reading the last pictures; they go back to the camera a little later.
    private val retired = ArrayDeque<Seen>()
    private var screen: Screen? = null
    private var next: Screen? = null
    private var targets = emptyList<Target>()

    private val gaps = Timings()
    private val work = Timings()
    private var lastFrameNs = 0L
    private var lastLogNs = 0L

    var clock = 0f
        private set

    @Volatile var showStats = false

    /** From the tracking thread. */
    fun offer(seen: Seen) {
        incoming.getAndSet(seen)?.picture?.close()
    }

    /** From the main thread. */
    fun tap(at: Vec2) {
        taps += at
    }

    /** From the main thread: leave whatever is on. */
    fun request(screen: Screen) {
        wishes += screen
    }

    /** From a screen; takes effect after the frame. */
    fun show(screen: Screen) {
        next = screen
    }

    override fun create(egl: Egl) {
        textures = PictureTextures(egl.display)
        val painter = Painter()
        gear = HeroGear()
        val figure = HeroFigure(gear)
        val kit = Kit(
            painter, TextPainter(painter, face), ToonPass(), PaintMask(), sounds, voice, words, shelf, deck,
            progress::hero, figure, delayS,
        )
        comic = ComicPass(textures)
        capes = Capes()
        hand = Stagehand(kit, games, title, progress, figure, Comic(figure, comicWords), this)
        next = first()
    }

    override fun draw(width: Int, height: Int, frameTimeNs: Long) {
        val began = System.nanoTime()
        val dt = if (lastFrameNs == 0L) 0f else (frameTimeNs - lastFrameNs) / 1e9f
        if (dt > 0f) gaps.add(dt * 1000)
        lastFrameNs = frameTimeNs
        // After a pause the world must not jump.
        val step = dt.coerceAtMost(MAX_STEP_S)
        clock += step
        wishes.poll()?.let { next = it }
        turnPage()

        val fresh = incoming.getAndSet(null)?.let(::advance) ?: false
        val players = shown?.tracked?.players.orEmpty()
        val time = shown?.tracked?.timeNs ?: 0L
        GLES30.glViewport(0, 0, width, height)
        screen?.update(hand, step, players, fresh, time, taps.poll())
        // The remote is told only of changes: a new screen, a pause.
        val now = screen?.targets().orEmpty()
        if (now != targets) {
            targets = now
            onTargets(now)
        }

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val seen = shown
        val picture = seen?.picture
        val map = if (picture == null) PictureMap.of(0, 0f, 0f, 1f, 1f, mirror = true)
        else seen.framing.let {
            PictureMap.of(picture.rotation, it.left, it.top, it.width, it.height, mirror = true)
        }
        comic.draw(picture, map, width, height, screen?.colour ?: 1f, hand.kit.paint)
        // Without knowing where exactly the players are, a cape would cover them. Pretend players are drawn
        // afterwards.
        val known = if (picture == null) 1 else seen?.cutOuts?.size ?: 0
        if (players.size <= known) capes.draw(hand.kit, players, step, clock)
        if (seen != null && picture == null) players.forEach { drawFigure(hand.kit.painter, it) }
        gear.draw(hand.kit, players)
        screen?.draw(hand, players)
        if (showStats) hand.kit.say(stats(), Vec2(0.03f, 0.96f), 0.045f, Tokens.PAPER, align = 0f)
        hand.kit.painter.flush()
        work.add((System.nanoTime() - began) / 1e6f)
        log(frameTimeNs)
    }

    override fun release() {
        screen?.leave()
        incoming.getAndSet(null)?.picture?.close()
        shown?.picture?.close()
        retired.forEach { it.picture?.close() }
        retired.clear()
        shown = null
        games.forEach { it.release() }
        hand.figure.release()
        gear.release()
        capes.release()
        textures.release()
    }

    private fun turnPage() {
        val to = next ?: return
        next = null
        screen?.leave()
        screen = to
        taps.clear()
        onLively(to.lively)
        to.enter(hand)
    }

    private fun advance(seen: Seen): Boolean {
        shown?.let { retired.addLast(it) }
        while (retired.size > KEEP) retired.removeFirst().picture?.close()
        shown = seen
        capes.people(seen.cutOuts)
        return true
    }

    private fun log(now: Long) {
        if (now - lastLogNs < LOG_NS) return
        lastLogNs = now
        Log.i(
            TAG,
            String.format(
                Locale.ROOT, "draw avg %.1f ms, p99 %.1f, over 20 ms %.2f%%, work p50 %.1f p99 %.1f | %s",
                gaps.average(), gaps.percentile(0.99f), gaps.share(SLOW_MS) * 100,
                work.percentile(0.5f), work.percentile(0.99f), stats(),
            ),
        )
    }

    private companion object {
        const val TAG = "Whoosh.Perf"
        const val KEEP = 2
        const val LOG_NS = 2_000_000_000L
        const val SLOW_MS = 20f
        const val MAX_STEP_S = 0.05f
    }
}
