package com.whoosh.run

import com.whoosh.audio.Line
import com.whoosh.audio.Sfx
import com.whoosh.game.Player
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.ui.GameRound
import com.whoosh.ui.Hud
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.pop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shows a [RunRound]. Each runner's path comes from above their head to their feet. Its edges run beside
 * the body, and things come down along them, growing as they come. What crosses the path is shown only
 * near where it is passed, so that nothing stays in front of the runner's face.
 */
internal class RunScene(
    private val kit: Kit,
    private val round: RunRound,
    seed: Int,
) : GameRound {
    private class Splash(val at: Vec2, val size: Float, val colour: Int, val shape: Float, var age: Float = 0f)

    private class Shout(val text: String, val at: Vec2, val colour: Int, var age: Float = 0f)

    private val random = Random(seed + 1)
    private val hud = Hud(kit, Rules.STARS)
    private val splashes = mutableListOf<Splash>()
    private val shouts = mutableListOf<Shout>()
    private var clock = 0f
    private var run = 0f
    private var shownColour = 0f
    private var endedAt = Float.NaN
    private var won: Int? = null
    private var warned = 0
    private var burstAt: Vec2? = null

    override val colour: Float get() = shownColour

    override val stars: Int? get() = won.takeIf { clock - endedAt > END_S }

    override fun update(dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long) {
        clock += dt
        round.update(dt, players).forEach(::happen)
        shownColour += (round.colour - shownColour) * min(1f, dt * 3f)
        // The path's marks move faster while somebody runs in place.
        run += dt * (if (round.poses.any { it?.running == true }) 2.2f else 0.8f)
        splashes.forEach { it.age += dt }
        splashes.removeAll { it.age > SPLASH_S }
        shouts.forEach { it.age += dt }
        shouts.removeAll { it.age > SHOUT_S }
    }

    override fun draw(players: List<Player>) {
        for (slot in round.score.indices) round.moves(slot)?.let { drawPath(Path(it)) }
        for (thing in round.things.sortedBy { -it.arrives }) round.moves(thing.slot)?.let { drawThing(thing, Path(it)) }
        if (round.sprinting) drawPot()
        drawSplashes()
        for (s in shouts) {
            val size = 0.16f * pop(s.age) * min(1f, (SHOUT_S - s.age) * 6f)
            kit.painter.burst(s.at, size, s.colour, turn = 0.2f)
            kit.say(s.text, s.at, size * 0.72f)
        }
        hud.draw(round.score, round.colour, shownColour, round.timeLeft / WHOLE_S, round.hearts)
    }

    override fun release() = Unit

    /** A runner's path in stage units: where it starts, where their feet are, and how wide a lane is. */
    private class Path(moves: Moves) {
        val size = moves.size
        val middle = moves.middle
        val shoulders = moves.shoulders
        val feet = (shoulders + FEET * size).coerceAtMost(0.97f)
        val far = Vec2(middle, (shoulders - FAR * size).coerceAtLeast(0.17f))
        val lane = LANE * size

        /**
         * Where something [ahead] of the feet (1 far away, 0 at them) at height [above] the feet in [lane]
         * is. Far away the path is narrower, but never narrower than the runner, so its edges pass beside them.
         */
        fun at(ahead: Float, above: Float, lane: Float): Vec2 {
            val near = near(ahead)
            val y = far.y + (feet - above - far.y) * near
            val wide = (EDGE_FAR + (EDGE_NEAR - EDGE_FAR) * near) / EDGE_NEAR
            return Vec2(middle + lane * this.lane * wide, y)
        }

        /** A point on the left (-1) or right (1) edge. */
        fun edge(ahead: Float, above: Float, side: Float) = at(ahead, above, side * EDGE_NEAR / LANE)

        /** How big something [ahead] of the feet looks, 1 at the feet. */
        fun near(ahead: Float): Float {
            val t = 1f - ahead.coerceIn(0f, 1f)
            return 0.12f + 0.88f * t * t
        }
    }

    private fun ahead(thing: Thing) = (thing.arrives - round.time) / round.rules.approach

    private fun drawPath(path: Path) {
        val p = kit.painter
        for (side in listOf(-1f, 1f)) {
            val from = path.edge(1f, 0f, side)
            val to = path.edge(0f, 0f, side)
            p.line(from, to, 0.012f, Tokens.INK, 0.03f)
            p.line(from, to, 0.006f, Tokens.PAPER, 0.018f)
        }
        // Dashes on the ground near the feet, coming closer, so that the path seems to move.
        for (between in listOf(-0.5f, 0.5f)) repeat(DASHES) { i ->
            val ahead = GROUND * (1f - (i + run % 1f) / DASHES)
            val a = path.at(ahead, 0f, between)
            val b = path.at(ahead - 0.03f, 0f, between)
            p.line(a, b, 0.012f * path.near(ahead), Tokens.PAPER, 0.02f * path.near(ahead))
        }
    }

    private fun drawThing(thing: Thing, path: Path) {
        val ahead = ahead(thing)
        val near = path.near(ahead)
        val s = path.size * near
        when (thing.kind) {
            Kind.HURDLE -> {
                val left = path.edge(ahead, 0f, -1f)
                val right = path.edge(ahead, 0f, 1f)
                hurdle(left, right, s, across = ahead < GROUND)
                if (ahead < CUE) for (post in listOf(left, right)) arrow(post - Vec2(0f, s * (HURDLE + 0.7f)), Vec2(0f, -1f), s)
            }
            Kind.BAR -> {
                val left = path.edge(ahead, BAR * path.size, -1f)
                val right = path.edge(ahead, BAR * path.size, 1f)
                bar(left, right, s, across = ahead < OVERHEAD)
                if (ahead < CUE) for (end in listOf(left, right)) arrow(end + Vec2(0f, s * 0.9f), Vec2(0f, 1f), s)
            }
            Kind.PUDDLE -> {
                if (ahead < GROUND) for (lane in thing.lanes) puddle(path.at(ahead, 0f, lane.offset.toFloat()), s)
                val free = Lane.entries.filter { it !in thing.lanes }
                val to = free.minByOrNull { kotlin.math.abs(it.offset - thing.lanes.first().offset) } ?: return
                val from = thing.lanes.minByOrNull { kotlin.math.abs(it.offset - to.offset) } ?: return
                val side = (to.offset - from.offset).toFloat()
                if (ahead < CUE) arrow(path.edge(ahead, ARROW * path.size, side), Vec2(side, 0f), s)
            }
            Kind.DROP -> if (ahead < GROUND) drop(path.at(ahead, DROP * path.size, thing.lanes.first().offset.toFloat()), s, thing.id)
        }
    }

    /** A striped fence across the path, about knee high; far away only its posts show, beside the runner. */
    private fun hurdle(left: Vec2, right: Vec2, s: Float, across: Boolean) {
        val p = kit.painter
        val up = Vec2(0f, -s * HURDLE)
        for (post in listOf(left, right)) {
            p.stick(post, post + up, s * 0.16f, Tokens.INK)
            p.stick(post, post + up, s * 0.1f, Tokens.PAPER)
        }
        if (!across) return
        p.stick(left + up, right + up, s * 0.3f, Tokens.INK)
        val stripes = 6
        repeat(stripes) { i ->
            val a = left + up + (right - left) * (i / stripes.toFloat())
            val b = left + up + (right - left) * ((i + 1) / stripes.toFloat())
            p.stick(a, b, s * 0.22f, if (i % 2 == 0) Tokens.PAINT[0] else Tokens.PAPER)
        }
    }

    /** A flag on each edge, and near the runner a soft pole between them above the head. */
    private fun bar(left: Vec2, right: Vec2, s: Float, across: Boolean) {
        val p = kit.painter
        if (across) {
            p.stick(left, right, s * 0.3f, Tokens.INK)
            p.stick(left, right, s * 0.22f, Tokens.PAINT[4])
        }
        for ((end, way) in listOf(left to -1f, right to 1f)) {
            p.triangle(end, end + Vec2(way * s * 0.5f, s * 0.2f), end + Vec2(0f, s * 0.45f), Tokens.GOOD)
        }
    }

    /** Blot's ink on the ground. */
    private fun puddle(at: Vec2, s: Float) {
        repeat(7) { i ->
            val a = i * PI / 3.5 + 0.4
            kit.painter.disc(at + Vec2(cos(a).toFloat() * s * 0.55f, sin(a).toFloat() * s * 0.18f), s * 0.28f, Tokens.INK)
        }
        kit.painter.disc(at, s * 0.45f, Tokens.INK)
    }

    private fun drop(at: Vec2, s: Float, id: Int) {
        val colour = Tokens.PAINT[id % Tokens.PAINT.size]
        val bob = Vec2(0f, sin(clock * 4f + id) * s * 0.08f)
        kit.painter.disc(at + bob, s * 0.36f, Tokens.INK)
        kit.painter.triangle(at + bob + Vec2(-s * 0.3f, -s * 0.12f), at + bob + Vec2(s * 0.3f, -s * 0.12f), at + bob + Vec2(0f, -s * 0.62f), Tokens.INK)
        kit.painter.disc(at + bob, s * 0.3f, colour)
        kit.painter.triangle(at + bob + Vec2(-s * 0.24f, -s * 0.12f), at + bob + Vec2(s * 0.24f, -s * 0.12f), at + bob + Vec2(0f, -s * 0.54f), colour)
        kit.painter.disc(at + bob + Vec2(-s * 0.1f, -s * 0.08f), s * 0.07f, Tokens.PAPER)
    }

    /** Which way to go: up over, down under, or aside. Pictures only, no words. */
    private fun arrow(at: Vec2, way: Vec2, s: Float) {
        val across = Vec2(-way.y, way.x)
        val grow = 1f + 0.12f * sin(clock * 12f)
        for ((k, colour) in listOf(1.3f to Tokens.INK, 1f to Tokens.GOOD)) {
            val half = s * 0.32f * k * grow
            val tip = at + way * (s * 0.55f * grow + s * 0.1f * (k - 1f))
            kit.painter.triangle(at + across * half, at - across * half, tip, colour)
        }
    }

    /** The finale's pot, filling as the runners run in place; it bursts when full. */
    private fun drawPot() {
        val at = Vec2(Stage.WIDTH / 2, 0.3f)
        if (burstAt != null) return
        val p = kit.painter
        val w = 0.2f
        val h = 0.22f
        val shake = Vec2(sin(clock * 50f) * 0.01f * round.pot, 0f)
        p.rect(at.x - w / 2 - 0.012f + shake.x, at.y - h / 2 - 0.012f, w + 0.024f, h + 0.024f, Tokens.INK)
        p.rect(at.x - w / 2 + shake.x, at.y - h / 2, w, h, Tokens.PAPER)
        val filled = h * round.pot
        val colour = Tokens.PAINT[((clock * 3).toInt()) % Tokens.PAINT.size]
        p.rect(at.x - w / 2 + shake.x, at.y + h / 2 - filled, w, filled, colour)
        p.ring(at - Vec2(0f, h * 0.62f), w * 0.42f, 0.014f, Tokens.INK, 0.5f)
    }

    private fun happen(event: Happening) {
        when (event) {
            is Happening.Appeared -> if (event.what.kind != Kind.DROP && warned++ < 2) kit.voice.say(Line.WATCH_OUT)
            is Happening.Passed -> passed(event.what)
            is Happening.Missed -> missed(event.what, event.costsHeart)
            is Happening.Sprint -> {
                kit.sounds.play(Sfx.GO)
                kit.voice.say(Line.GO, matters = true)
            }
            is Happening.Filled -> kaboom()
            is Happening.Over -> {
                won = event.stars
                endedAt = clock
            }
        }
    }

    private fun passed(thing: Thing) {
        val path = round.moves(thing.slot)?.let(::Path) ?: return
        val at = path.at(0f, path.size * (if (thing.kind == Kind.BAR) BAR else HURDLE * 0.5f), 0f)
        val colour = Tokens.PAINT[random.nextInt(Tokens.PAINT.size)]
        splash(at, path.size * 1.4f, colour)
        kit.paint.splat(at, path.size * 2f, random.nextFloat() * 6f)
        if (thing.kind == Kind.DROP) {
            kit.sounds.play(Sfx.POP, 0.8f, 1.2f + random.nextFloat() * 0.3f)
        } else {
            kit.sounds.play(Sfx.STAR, 0.7f)
            if (random.nextInt(3) == 0) kit.voice.praise(random.nextInt(100))
        }
    }

    private fun missed(thing: Thing, costsHeart: Boolean) {
        if (thing.kind == Kind.DROP) return
        val path = round.moves(thing.slot)?.let(::Path) ?: return
        splash(path.at(0f, path.size * HURDLE, 0f), path.size, Tokens.INK)
        kit.sounds.play(if (costsHeart) Sfx.INK else Sfx.MISS, 0.6f)
    }

    private fun kaboom() {
        val middle = Vec2(Stage.WIDTH / 2, 0.3f)
        burstAt = middle
        repeat(6) { i -> splash(middle + Vec2(cos(i * PI / 3).toFloat(), sin(i * PI / 3).toFloat()) * 0.18f, 0.3f, Tokens.PAINT[i]) }
        repeat(22) {
            kit.paint.splat(Vec2(random.nextFloat() * Stage.WIDTH, random.nextFloat()), 0.25f + random.nextFloat() * 0.2f, random.nextFloat() * 6f)
        }
        shouts += Shout(kit.words[0], middle, Tokens.PAINT[0])
        kit.sounds.play(Sfx.KASPLASH)
        kit.voice.say(Line.KASPLASH, matters = true)
    }

    private fun splash(at: Vec2, size: Float, colour: Int) {
        splashes += Splash(at, size, colour, random.nextFloat() * 6f)
        if (splashes.size > 24) splashes.removeAt(0)
    }

    private fun drawSplashes() {
        for (s in splashes) {
            val grow = pop(s.age, 0.15f) * min(1f, (SPLASH_S - s.age) / 0.25f)
            kit.painter.disc(s.at, s.size * 0.4f * grow, s.colour)
            repeat(8) { i ->
                val a = s.shape + i * 0.785f
                val tip = s.at + Vec2(cos(a), sin(a)) * (s.size * grow * (0.45f + 0.3f * kotlin.math.abs(sin(s.shape * 3 + i))))
                kit.painter.line(s.at, tip, s.size * grow * 0.2f, s.colour, s.size * grow * 0.06f)
                kit.painter.disc(tip, s.size * grow * 0.07f, s.colour)
            }
        }
    }

    private companion object {
        const val END_S = 2f
        const val SPLASH_S = 1f
        const val SHOUT_S = 0.9f
        const val WHOLE_S = Rules.RUN_S + Rules.SPRINT_S
        const val DASHES = 6

        /** In shoulder widths: feet below the shoulders, the path's start above them, a lane's width. */
        const val FEET = 3.4f
        const val FAR = 1.6f
        const val LANE = 1.3f

        /** Heights above the feet, in shoulder widths. */
        const val HURDLE = 1.0f
        /** About the forehead of someone standing: ducking takes the head under it. */
        const val BAR = 4.1f
        const val DROP = 1.8f

        /** In shoulder widths from the middle: the edges beside the head, and at the feet. */
        const val EDGE_FAR = 1.3f
        const val EDGE_NEAR = 1.95f

        /** Height above the feet of the arrow round a puddle: beside the hips. */
        const val ARROW = 1.8f

        /** Arrows show for the last part of the way. */
        const val CUE = 0.5f

        /** Things on the ground, and a hurdle's bar, show only this near: below the runner's hips. */
        const val GROUND = 0.18f

        /** A bar's pole shows this near: above the head all the way. */
        const val OVERHEAD = 0.45f
    }
}
