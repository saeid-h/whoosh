package com.whoosh.fruit

import com.whoosh.audio.Sfx
import com.whoosh.game.Hand
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.render.MeshSlicer
import com.whoosh.render.Packed
import com.whoosh.render.Solid
import com.whoosh.render.Turn
import com.whoosh.render.Vec3
import com.whoosh.ui.GameRound
import com.whoosh.ui.Kit
import com.whoosh.ui.Ribbon
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.heart
import com.whoosh.ui.pop
import com.whoosh.ui.star
import java.util.concurrent.Callable
import java.util.concurrent.Future
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Shows a [FruitRound]: flying fruit, cut pieces, juice, bursts, sounds and the score. */
internal class FruitScene(
    private val game: FruitGame,
    private val kit: Kit,
    private val round: FruitRound,
    private val people: Int,
    seed: Int,
) : GameRound {
    private class Spin(val axis: Vec3, val speed: Float, val start: Float)

    private class Piece(
        val solid: Solid, var at: Vec2, var velocity: Vec2, val size: Float,
        var turn: Turn, val open: Vec3, var age: Float = 0f,
    )

    /** A cut being worked out; the whole fruit is shown until it is done, a frame or two. */
    private class Cutting(
        val what: Flying, val turn: Turn, val way: Vec2, val normal: Vec3,
        val halves: Future<Pair<Packed?, Packed?>>,
    )

    private class Drop(var at: Vec2, var velocity: Vec2, val size: Float, val colour: Int, var age: Float = 0f)

    private class Splash(val at: Vec2, val size: Float, val colour: Int, val shape: Float, val stay: Float, var age: Float = 0f)

    private class Shout(val text: String, val at: Vec2, val size: Float, val colour: Int, var age: Float = 0f)

    private val random = Random(seed + 1)
    private val spins = HashMap<Int, Spin>()
    private val pieces = mutableListOf<Piece>()
    private val cutting = mutableListOf<Cutting>()
    private val drops = mutableListOf<Drop>()
    private val splashes = mutableListOf<Splash>()
    private val shouts = mutableListOf<Shout>()
    private val ribbons = HashMap<Pair<Int, Side>, Ribbon>()
    private var slowFor = 0f
    private var giantShake = 0f
    private var clock = 0f
    private var shownColour = 0f
    private var endedAt = Float.NaN
    private var won: Int? = null

    override val colour: Float get() = shownColour

    /** The finished picture is shown for a moment before the result. */
    override val stars: Int? get() = won.takeIf { clock - endedAt > END_S }

    override fun update(dt: Float, players: List<Player>, fresh: Boolean) {
        clock += dt
        slowFor -= dt
        val step = if (slowFor > 0f) dt * SLOW else dt
        round.update(step, players, fresh).forEach(::happen)
        shownColour += (round.colour - shownColour) * min(1f, dt * 3f)
        if (fresh) follow(players)
        animate(step)
    }

    override fun draw(players: List<Player>) {
        part()
        drawSplashes()
        kit.painter.flush()
        kit.toon.begin()
        for (thing in round.flying) if (thing.kind != Kind.INK) drawFruit(thing)
        for (cut in cutting) kit.toon.draw(game.solid(cut.what.kind), cut.what.at, cut.what.radius, cut.turn)
        for (piece in pieces) kit.toon.draw(piece.solid, piece.at, piece.size, piece.turn)
        kit.toon.end()
        for (thing in round.flying) if (thing.kind == Kind.INK) drawInk(thing)
        drawDrops()
        drawHands(players)
        drawShouts()
        drawHud()
    }

    override fun release() = pieces.forEach { it.solid.release() }

    private fun happen(event: Happening) {
        when (event) {
            is Happening.Launched -> {
                spins[event.what.id] = Spin(
                    Vec3(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() * 0.6f),
                    (if (event.what.kind == Kind.STAR) 1.2f else 2.2f) * (0.6f + random.nextFloat()),
                    random.nextFloat() * 6f,
                )
                kit.sounds.play(Sfx.SWISH, 0.25f, 0.8f + random.nextFloat() * 0.5f)
            }
            is Happening.Cut -> cut(event)
            is Happening.Missed -> kit.sounds.play(Sfx.MISS, 0.3f)
            is Happening.InkHit -> ink(event)
            is Happening.Combo -> {
                slowFor = SLOW_S
                shout(kit.words[random.nextInt(kit.words.size)], event.at - Vec2(0f, 0.1f), 0.17f, Tokens.GOOD)
                kit.sounds.play(Sfx.COMBO)
            }
            is Happening.SuperHands -> kit.sounds.play(Sfx.SUPER)
            is Happening.GiantHit -> hitGiant(event)
            is Happening.Finale -> {
                kit.sounds.play(Sfx.GO)
                giantShake = 0.6f
            }
            is Happening.Over -> {
                won = event.stars
                endedAt = clock
            }
        }
    }

    private fun cut(event: Happening.Cut) {
        val what = event.what
        val look = checkNotNull(Looks.of(what.kind))
        spins.remove(what.id)?.let { halve(what, look, it, event.way) }
        splash(what.at, what.radius * 2.6f, look.juice)
        spray(what.at, event.way, look.juice, 14, what.radius)
        kit.paint.splat(what.at, what.radius * 2.6f, random.nextFloat() * 6f)
        kit.sounds.play(Sfx.SPLAT, 0.9f, 0.85f + random.nextFloat() * 0.4f)
    }

    private fun halve(what: Flying, look: Look, spin: Spin, way: Vec2) {
        val turn = turnOf(what, spin)
        // The cut contains the swing and the line of sight, so both halves are seen side by side.
        val swing = Vec3(way.x, -way.y, 0f)
        val normal = swing cross Vec3(0f, 0f, 1f)
        val halves = game.cutter.submit(Callable {
            val (front, back) = MeshSlicer.cut(look.mesh, turn.back(normal), 0f, look.flesh)
            front?.let(::Packed) to back?.let(::Packed)
        })
        cutting += Cutting(what, turn, way, normal, halves)
    }

    private fun part() {
        for (cut in cutting.filter { it.halves.isDone }) {
            cutting -= cut
            val (front, back) = cut.halves.get()
            piece(cut, front, 1f)
            piece(cut, back, -1f)
        }
    }

    private fun piece(cut: Cutting, half: Packed?, side: Float) {
        if (half == null) return
        val apart = Vec2(cut.normal.x, -cut.normal.y) * (side * 0.42f)
        // Turning about the swing opens the halves like a book, flesh towards the player.
        val open = (cut.normal * -side) cross Vec3(0f, 0f, 1f)
        val velocity = cut.what.velocity * 0.35f + apart + cut.way * 0.2f
        pieces += Piece(Solid(half), cut.what.at, velocity, cut.what.radius, cut.turn, open)
    }

    private fun ink(event: Happening.InkHit) {
        spins.remove(event.what.id)
        splash(event.what.at, 0.2f, Tokens.INK, stay = 3f)
        spray(event.what.at, Vec2(0f, -1f), Tokens.INK, 10, event.what.radius)
        kit.sounds.play(Sfx.INK)
    }

    private fun hitGiant(event: Happening.GiantHit) {
        giantShake = 0.35f
        val juice = checkNotNull(Looks.of(Kind.GIANT)).juice
        spray(event.at, event.way, juice, 12, 0.12f)
        splash(event.at, 0.16f, Tokens.PAINT[random.nextInt(Tokens.PAINT.size)])
        kit.paint.splat(event.at, 0.28f, random.nextFloat() * 6f)
        kit.sounds.play(Sfx.THUD, 1f, 0.8f + 0.5f * (1f - event.left / (Rules.GIANT_HITS * people.toFloat())))
        if (event.left == 0) kasplash()
    }

    private fun kasplash() {
        val giant = round.flying.firstOrNull { it.kind == Kind.GIANT }
        val middle = giant?.at ?: Vec2(Stage.WIDTH / 2, 0.45f)
        val look = checkNotNull(Looks.of(Kind.GIANT))
        giant?.let { halve(it, look, Spin(Vec3(0f, 1f, 0f), 0f, 0f), Vec2(0.3f, 1f) * 0.958f) }
        round.flying.clear()
        repeat(6) { i ->
            val a = i * PI / 3
            spray(middle, Vec2(cos(a).toFloat(), sin(a).toFloat()), Tokens.PAINT[i], 16, 0.2f)
        }
        repeat(22) {
            kit.paint.splat(
                Vec2(random.nextFloat() * Stage.WIDTH, random.nextFloat()), 0.25f + random.nextFloat() * 0.2f,
                random.nextFloat() * 6f,
            )
        }
        shout(kit.words[0], middle, 0.3f, Tokens.PAINT[0])
        kit.sounds.play(Sfx.KASPLASH)
    }

    private fun shout(text: String, at: Vec2, size: Float, colour: Int) {
        val x = at.x.coerceIn(size * 1.2f, Stage.WIDTH - size * 1.2f)
        shouts += Shout(text, Vec2(x, at.y.coerceIn(0.2f, 0.8f)), size, colour)
    }

    private fun splash(at: Vec2, size: Float, colour: Int, stay: Float = 1.1f) {
        splashes += Splash(at, size, colour, random.nextFloat() * 6f, stay)
        if (splashes.size > 24) splashes.removeAt(0)
    }

    private fun spray(at: Vec2, way: Vec2, colour: Int, count: Int, size: Float) = repeat(count) {
        val angle = random.nextFloat() * 2 * PI
        val out = Vec2(cos(angle).toFloat(), sin(angle).toFloat()) * (0.15f + random.nextFloat() * 0.5f)
        drops += Drop(at, out + way * (0.5f * random.nextFloat()), size * (0.08f + 0.14f * random.nextFloat()), colour)
    }

    private fun follow(players: List<Player>) {
        for (player in players) for (side in Side.entries) {
            val hand: Hand? = if (side == Side.LEFT) player.left else player.right
            ribbons.getOrPut(player.slot to side) { Ribbon() }.follow(hand?.at, clock)
        }
    }

    private fun animate(dt: Float) {
        giantShake -= dt
        for (p in pieces) {
            p.age += dt
            p.velocity = p.velocity + Vec2(0f, 1.1f * dt)
            p.at = p.at + p.velocity * dt
            if (p.age < OPEN_S) p.turn = Turn.about(p.open, dt * OPEN_ANGLE / OPEN_S) * p.turn
        }
        pieces.removeAll { p -> (p.at.y > 1.5f).also { if (it) p.solid.release() } }
        for (d in drops) {
            d.age += dt
            d.velocity = d.velocity + Vec2(0f, 1.6f * dt)
            d.at = d.at + d.velocity * dt
        }
        drops.removeAll { it.age > 0.9f }
        splashes.forEach { it.age += dt }
        splashes.removeAll { it.age > it.stay }
        shouts.forEach { it.age += dt }
        shouts.removeAll { it.age > SHOUT_S }
    }

    private fun turnOf(what: Flying, spin: Spin) = Turn.about(spin.axis, spin.start + spin.speed * what.age)

    private fun drawFruit(thing: Flying) {
        if (thing.kind == Kind.GIANT) {
            val shake = if (giantShake > 0f) sin(clock * 60f) * 0.012f else 0f
            val grow = 1f + 0.03f * sin(clock * 4f)
            kit.toon.draw(
                game.solid(thing.kind), thing.at + Vec2(shake, 0f), thing.radius * grow,
                Turn.about(Vec3(0.1f, 1f, 0f), clock * 0.5f), line = 0.011f,
            )
            return
        }
        val spin = spins[thing.id] ?: return
        kit.toon.draw(game.solid(thing.kind), thing.at, thing.radius, turnOf(thing, spin))
    }

    /** Blot's helpers: round, inky and more silly than scary. */
    private fun drawInk(thing: Flying) {
        val r = thing.radius
        repeat(8) { i ->
            val a = i * PI / 4 + clock
            val bump = r * (0.72f + 0.10f * sin(clock * 6 + i * 2f))
            kit.painter.disc(thing.at + Vec2(cos(a).toFloat(), sin(a).toFloat()) * bump, r * 0.34f, Tokens.INK)
        }
        kit.painter.disc(thing.at, r * 0.88f, Tokens.INK)
        for (x in listOf(-0.32f, 0.32f)) {
            kit.painter.disc(thing.at + Vec2(r * x, -r * 0.15f), r * 0.27f, Tokens.PAPER)
            kit.painter.disc(thing.at + Vec2(r * (x + 0.06f * sin(clock * 5f)), -r * 0.10f), r * 0.12f, Tokens.INK)
        }
        kit.painter.ring(thing.at + Vec2(0f, r * 0.28f), r * 0.2f, r * 0.07f, Tokens.PAPER)
    }

    private fun drawSplashes() {
        for (s in splashes) {
            // Shrinks away at the end: see-through shapes would show where they overlap.
            val grow = pop(s.age, 0.15f) * min(1f, (s.stay - s.age) / FADE_S)
            val colour = s.colour
            kit.painter.disc(s.at, s.size * 0.46f * grow, colour)
            repeat(9) { i ->
                val a = s.shape + i * 0.698f
                val far = s.size * grow * (0.50f + 0.38f * abs(sin(s.shape * 3 + i * 1.7f)))
                val tip = s.at + Vec2(cos(a), sin(a)) * far
                val thick = s.size * grow * (0.09f + 0.09f * abs(sin(s.shape + i * 2.3f)))
                // Runners thin out towards a drop, the way thrown paint does.
                kit.painter.line(s.at, tip, thick * 3f, colour, thick * 0.8f)
                kit.painter.disc(tip, thick, colour)
            }
        }
    }

    private fun drawDrops() {
        for (d in drops) kit.painter.disc(d.at, d.size + 0.004f, Tokens.INK)
        for (d in drops) kit.painter.disc(d.at, d.size, d.colour)
    }

    private fun drawHands(players: List<Player>) {
        for (player in players) for (side in Side.entries) {
            val strong = if (round.superHands(player.slot)) 1.7f else 1f
            val tint = if (side == Side.LEFT) Tokens.LEFT else Tokens.RIGHT
            val width = player.body.scale * 0.26f * strong
            ribbons[player.slot to side]?.draw(kit.painter, width, tint)
            val hand = (if (side == Side.LEFT) player.left else player.right) ?: continue
            if (strong > 1f) kit.painter.burst(hand.at, width * 1.5f, Tokens.GOOD, 9, clock * 3f)
            if (side == Side.LEFT) {
                kit.painter.disc(hand.at, width * 0.85f, Tokens.INK)
                kit.painter.disc(hand.at, width * 0.62f, tint)
            } else {
                kit.painter.diamond(hand.at, width * 1.1f, Tokens.INK)
                kit.painter.diamond(hand.at, width * 0.8f, tint)
            }
        }
    }

    private fun drawShouts() {
        for (s in shouts) {
            val size = s.size * pop(s.age) * min(1f, (SHOUT_S - s.age) * 6f)
            kit.painter.burst(s.at, size, s.colour, turn = 0.2f)
            kit.say(s.text, s.at, size * 0.72f)
        }
    }

    private fun drawHud() {
        val p = kit.painter
        for (slot in 0 until people) {
            val tint = if (slot == 0) Tokens.P1 else Tokens.P2
            val x = if (slot == 0) 0.13f else Stage.WIDTH - 0.13f
            p.disc(Vec2(x, 0.11f), 0.073f, Tokens.INK)
            p.disc(Vec2(x, 0.11f), 0.064f, tint)
            kit.say(round.score[slot].toString(), Vec2(x, 0.11f), 0.1f)
        }
        // Colour won so far, with a star at each step.
        val left = Stage.WIDTH / 2 - BAR / 2
        p.rect(left - 0.008f, 0.052f, BAR + 0.016f, 0.056f, Tokens.INK)
        p.rect(left, 0.06f, BAR, 0.04f, Tokens.PAPER)
        val filled = BAR * shownColour
        Tokens.PAINT.forEachIndexed { i, colour ->
            val from = BAR * i / Tokens.PAINT.size
            val width = min(filled - from, BAR / Tokens.PAINT.size)
            if (width > 0f) p.rect(left + from, 0.06f, width, 0.04f, colour)
        }
        for (step in Rules.STARS) {
            p.star(Vec2(left + BAR * step, 0.08f), 0.03f, if (round.colour >= step) Tokens.GOOD else Tokens.QUIET)
        }
        val whole = Rules.WAVES_S + Rules.FINALE_S
        val clockAt = Vec2(left - 0.075f, 0.08f)
        p.disc(clockAt, 0.045f, Tokens.INK)
        p.ring(clockAt, 0.03f, 0.018f, Tokens.PAPER, round.timeLeft / whole)
        repeat(round.hearts) { p.heart(Vec2(left + BAR + 0.06f + it * 0.065f, 0.08f), 0.022f, Tokens.P1) }
    }

    private companion object {
        const val SLOW = 0.35f
        const val SLOW_S = 0.25f
        const val END_S = 2f
        const val OPEN_S = 0.35f
        const val OPEN_ANGLE = 1.15f
        const val SHOUT_S = 0.9f
        const val FADE_S = 0.25f
        const val BAR = 0.66f
    }
}
