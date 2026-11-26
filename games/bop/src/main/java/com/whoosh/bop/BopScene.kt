package com.whoosh.bop

import com.whoosh.audio.Line
import com.whoosh.audio.Sfx
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.render.Turn
import com.whoosh.render.Vec3
import com.whoosh.ui.GameRound
import com.whoosh.ui.HeroHands
import com.whoosh.ui.Hud
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.pop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Shows a [BopRound]: balloons, gloves, ink balls, the giant, paint and the score. */
internal class BopScene(
    private val game: BopGame,
    private val kit: Kit,
    private val round: BopRound,
    private val people: Int,
    seed: Int,
) : GameRound {
    /** A balloon nobody bopped, rising away. */
    private class Drift(val what: Balloon, var at: Vec2, var age: Float = 0f)

    /** A ball sent back by a glove. */
    private class Bounce(var at: Vec2, val velocity: Vec2, val radius: Float, var age: Float = 0f)

    private class Drop(var at: Vec2, var velocity: Vec2, val size: Float, val colour: Int, var age: Float = 0f)

    private class Splash(val at: Vec2, val size: Float, val colour: Int, val shape: Float, val stay: Float, var age: Float = 0f)

    private class Shout(val text: String, val at: Vec2, val size: Float, val colour: Int, var age: Float = 0f)

    private val random = Random(seed + 1)
    private val hud = Hud(kit, Rules.STARS)
    private val hands = HeroHands(kit, ribbonS = 0.15f, calls = true)
    private val drifts = mutableListOf<Drift>()
    private val bounces = mutableListOf<Bounce>()
    private val drops = mutableListOf<Drop>()
    private val splashes = mutableListOf<Splash>()
    private val shouts = mutableListOf<Shout>()
    private var giantShake = 0f
    private var clock = 0f
    private var shownColour = 0f
    private var endedAt = Float.NaN
    private var won: Int? = null
    private var popped: Vec2? = null
    private var warned = 0

    override val colour: Float get() = shownColour

    /** The finished picture is shown for a moment before the result. */
    override val stars: Int? get() = won.takeIf { clock - endedAt > END_S }

    override fun update(dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long) {
        clock += dt
        val giantBefore = round.giant?.at
        round.update(dt, players, fresh).forEach { happen(it, giantBefore) }
        shownColour += (round.colour - shownColour) * min(1f, dt * 3f)
        if (fresh) hands.follow(players, clock)
        animate(dt)
    }

    override fun draw(players: List<Player>) {
        drawSplashes()
        for (b in round.balloons) drawString(b.at + bob(b), b.radius * pop(b.age, 0.3f))
        for (d in drifts) drawString(d.at, d.what.radius * shrink(d.age))
        kit.painter.flush()
        kit.toon.begin()
        for (b in round.balloons) {
            kit.toon.draw(game.balloon(b.paint), b.at + bob(b), b.radius * pop(b.age, 0.3f), sway(b.id))
        }
        for (d in drifts) kit.toon.draw(game.balloon(d.what.paint), d.at, d.what.radius * shrink(d.age), sway(d.what.id))
        round.giant?.takeIf { popped == null }?.let { giant ->
            val shake = if (giantShake > 0f) sin(clock * 60f) * 0.01f else 0f
            kit.toon.draw(game.giant(), giant.at + Vec2(shake, 0f), giant.radius, sway(0), line = 0.011f)
        }
        kit.toon.end()
        for (b in round.balloons) face(b.at + bob(b), b.radius * pop(b.age, 0.3f), lookAt(players, b.slot, b.at))
        round.giant?.takeIf { popped == null }?.let { face(it.at, it.radius, lookAt(players, -1, it.at)) }
        for (ball in round.balls) drawBall(ball)
        for (b in bounces) blob(b.at, b.radius * shrink(b.age))
        drawDrops()
        drawHands(players)
        drawShouts()
        hud.draw(round.score, round.colour, shownColour, round.timeLeft / WHOLE_S, round.hearts)
    }

    override fun release() = Unit

    private fun happen(event: Happening, giantAt: Vec2?) {
        when (event) {
            is Happening.Appeared -> kit.sounds.play(Sfx.SWISH, 0.2f, 1.3f + random.nextFloat() * 0.3f)
            is Happening.Popped -> popBalloon(event)
            is Happening.FloatedAway -> {
                drifts += Drift(event.what, event.what.at)
                kit.sounds.play(Sfx.MISS, 0.25f)
            }
            is Happening.Coming -> {
                kit.sounds.play(Sfx.INK, 0.5f, 1.3f)
                // Said the first few times only: by then the shaking ball says it.
                if (warned++ < 3) kit.voice.say(Line.WATCH_OUT, matters = true)
            }
            is Happening.Dodged -> {
                kit.sounds.play(Sfx.STAR, 0.6f)
                kit.voice.praise(random.nextInt(100))
                kit.paint.splat(event.what.to, 0.2f, random.nextFloat() * 6f)
                splash(event.what.to, 0.12f, Tokens.PAINT[random.nextInt(Tokens.PAINT.size)])
            }
            is Happening.Blocked -> {
                bounces += Bounce(event.what.at, event.way * 1.2f, event.what.radius)
                kit.sounds.play(Sfx.BOING)
            }
            is Happening.Splotted -> splot(event.what)
            is Happening.Combo -> {
                shout(kit.words[random.nextInt(kit.words.size)], event.at - Vec2(0f, 0.1f), 0.17f, Tokens.GOOD)
                kit.sounds.play(Sfx.COMBO)
                kit.voice.praise(random.nextInt(100))
            }
            is Happening.GiantHit -> hitGiant(event, giantAt)
            is Happening.Finale -> {
                kit.sounds.play(Sfx.GO)
                kit.voice.say(Line.BIG_BALLOON, matters = true)
                giantShake = 0.6f
            }
            is Happening.Over -> {
                won = event.stars
                endedAt = clock
            }
        }
    }

    private fun popBalloon(event: Happening.Popped) {
        val b = event.what
        val colour = Tokens.PAINT[b.paint]
        // Smaller than a fruit's: a balloon waits near the face.
        splash(b.at, b.radius * 2f, colour)
        spray(b.at, event.way, colour, 14, b.radius)
        kit.paint.splat(b.at, b.radius * 2.6f, random.nextFloat() * 6f)
        kit.sounds.play(Sfx.POP, 1f, 0.85f + random.nextFloat() * 0.4f)
    }

    /** Ink on the side the ball came from, never over the face. */
    private fun splot(ball: Ball) {
        val way = (ball.to - ball.from).let { it * (1f / it.length.coerceAtLeast(1e-4f)) }
        val at = ball.at - way * (ball.radius * 0.6f)
        splash(at, ball.radius * 1.6f, Tokens.INK, stay = 1.5f)
        spray(at, way * -1f, Tokens.INK, 10, ball.radius)
        kit.sounds.play(Sfx.INK)
        kit.voice.say(Line.INK)
    }

    private fun hitGiant(event: Happening.GiantHit, at: Vec2?) {
        giantShake = 0.35f
        val colour = Tokens.PAINT[random.nextInt(Tokens.PAINT.size)]
        spray(event.at, event.way * -1f, colour, 12, 0.12f)
        kit.paint.splat(event.at, 0.28f, random.nextFloat() * 6f)
        kit.sounds.play(Sfx.BOING, 1f, 0.7f + 0.6f * (1f - event.left / (Rules.GIANT_HITS * people.toFloat())))
        if (event.left == 0) kaboom(round.giant?.at ?: at ?: Vec2(Stage.WIDTH / 2, 0.4f))
    }

    private fun kaboom(middle: Vec2) {
        popped = middle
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
        kit.sounds.play(Sfx.POP)
        kit.sounds.play(Sfx.KASPLASH)
        kit.voice.say(Line.KASPLASH, matters = true)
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

    private fun animate(dt: Float) {
        giantShake -= dt
        for (d in drifts) {
            d.age += dt
            d.at = d.at + Vec2(0f, -0.35f * dt)
        }
        drifts.removeAll { it.age > DRIFT_S }
        for (b in bounces) {
            b.age += dt
            b.at = b.at + b.velocity * dt
        }
        bounces.removeAll { it.age > DRIFT_S }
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

    private fun shrink(age: Float) = (1f - age / DRIFT_S).coerceAtLeast(0f)

    private fun bob(b: Balloon) = Vec2(0f, sin(clock * 2.2f + b.id) * b.radius * 0.08f)

    private fun sway(id: Int) = Turn.about(Vec3(0f, 0f, 1f), sin(clock * 1.7f + id) * 0.12f)

    /** The nearest hand of the balloon's player, or of anyone for the giant. */
    private fun lookAt(players: List<Player>, slot: Int, from: Vec2): Vec2? =
        players.filter { slot < 0 || it.slot == slot }.flatMap { it.hands }.minByOrNull { (it.at - from).length }?.at

    private fun drawString(knot: Vec2, r: Float) {
        if (r <= 0f) return
        var from = knot + Vec2(0f, r * 1.12f)
        repeat(4) { i ->
            val to = from + Vec2(sin(clock * 3f + i * 1.3f) * r * 0.12f, r * 0.35f)
            kit.painter.line(from, to, r * 0.05f, Tokens.INK)
            from = to
        }
    }

    /** Blot's balloons look surprised, and watch the glove coming. */
    private fun face(at: Vec2, r: Float, look: Vec2?) {
        if (r <= 0f) return
        val way = look?.let { (it - at).let { v -> v * (1f / v.length.coerceAtLeast(1e-4f)) } } ?: Vec2(0f, 0f)
        for (x in listOf(-0.3f, 0.3f)) {
            val eye = at + Vec2(r * x, -r * 0.2f)
            kit.painter.disc(eye, r * 0.25f, Tokens.INK)
            kit.painter.disc(eye, r * 0.20f, Tokens.PAPER)
            kit.painter.disc(eye + way * (r * 0.08f), r * 0.10f, Tokens.INK)
        }
        kit.painter.disc(at + Vec2(0f, r * 0.3f), r * 0.14f, Tokens.INK)
        kit.painter.disc(at + Vec2(0f, r * 0.32f), r * 0.07f, Tokens.P1)
    }

    private fun drawBall(ball: Ball) {
        if (round.flying(ball)) {
            blob(ball.at, ball.radius)
            return
        }
        // Shakes where it is, with an arrow for where it will go.
        val shake = Vec2(sin(clock * 40f) * ball.radius * 0.12f, 0f)
        val grow = pop(ball.age, 0.3f)
        val way = (ball.to - ball.from).let { it * (1f / it.length.coerceAtLeast(1e-4f)) }
        val across = Vec2(-way.y, way.x)
        val base = ball.from + way * (ball.radius * 1.5f)
        val tip = base + way * (ball.radius * 1.3f)
        for ((grow2, colour) in listOf(1.35f to Tokens.INK, 1f to Tokens.GOOD)) {
            val half = ball.radius * 0.45f * grow2
            kit.painter.triangle(base + across * half, base - across * half, tip + way * (ball.radius * 0.2f * (grow2 - 1f)), colour)
        }
        blob(ball.from + shake, ball.radius * grow)
    }

    /** Blot's ink: round, inky and more silly than scary. */
    private fun blob(at: Vec2, r: Float) {
        if (r <= 0f) return
        repeat(8) { i ->
            val a = i * PI / 4 + clock
            val bump = r * (0.72f + 0.10f * sin(clock * 6 + i * 2f))
            kit.painter.disc(at + Vec2(cos(a).toFloat(), sin(a).toFloat()) * bump, r * 0.34f, Tokens.INK)
        }
        kit.painter.disc(at, r * 0.88f, Tokens.INK)
        for (x in listOf(-0.32f, 0.32f)) {
            kit.painter.disc(at + Vec2(r * x, -r * 0.15f), r * 0.27f, Tokens.PAPER)
            kit.painter.disc(at + Vec2(r * (x + 0.06f * sin(clock * 5f)), -r * 0.10f), r * 0.12f, Tokens.INK)
        }
        kit.painter.ring(at + Vec2(0f, r * 0.28f), r * 0.2f, r * 0.07f, Tokens.PAPER)
    }

    private fun drawSplashes() {
        for (s in splashes) {
            // Shrinks away at the end: see-through shapes would show where they overlap.
            val grow = pop(s.age, 0.15f) * min(1f, (s.stay - s.age) / FADE_S)
            kit.painter.disc(s.at, s.size * 0.46f * grow, s.colour)
            repeat(9) { i ->
                val a = s.shape + i * 0.698f
                val far = s.size * grow * (0.50f + 0.38f * abs(sin(s.shape * 3 + i * 1.7f)))
                val tip = s.at + Vec2(cos(a), sin(a)) * far
                val thick = s.size * grow * (0.09f + 0.09f * abs(sin(s.shape + i * 2.3f)))
                kit.painter.line(s.at, tip, thick * 3f, s.colour, thick * 0.8f)
                kit.painter.disc(tip, thick, s.colour)
            }
        }
    }

    private fun drawDrops() {
        for (d in drops) kit.painter.disc(d.at, d.size + 0.004f, Tokens.INK)
        for (d in drops) kit.painter.disc(d.at, d.size, d.colour)
    }

    private fun drawHands(players: List<Player>) {
        hands.draw(players, clock) { it.body.scale * 0.26f }
        for (player in players) for (hand in player.hands) {
            val left = hand.side == Side.LEFT
            val elbow = player.body[if (left) Joint.LEFT_ELBOW else Joint.RIGHT_ELBOW].at
            kit.painter.glove(kit.hero(player.slot).suit, hand.side, hand.at, hand.at - elbow, player.body.scale * Rules.GLOVE)
        }
    }

    private fun drawShouts() {
        for (s in shouts) {
            val size = s.size * pop(s.age) * min(1f, (SHOUT_S - s.age) * 6f)
            kit.painter.burst(s.at, size, s.colour, turn = 0.2f)
            kit.say(s.text, s.at, size * 0.72f)
        }
    }

    private companion object {
        const val END_S = 2f
        const val DRIFT_S = 0.8f
        const val SHOUT_S = 0.9f
        const val FADE_S = 0.25f
        const val WHOLE_S = Rules.WAVES_S + Rules.FINALE_S
    }
}
