package com.whoosh.freeze

import com.whoosh.audio.Line
import com.whoosh.audio.Part
import com.whoosh.audio.Sfx
import com.whoosh.audio.Song
import com.whoosh.game.Player
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.ui.GameRound
import com.whoosh.ui.Hud
import com.whoosh.ui.Kit
import com.whoosh.ui.SongRun
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.hand
import com.whoosh.ui.pop
import com.whoosh.ui.star
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shows a [FreezeRound]: the song, which stops for every freeze; a hero who dances along and then
 * strikes the pose; paint from dancing hands; and a sparkle round everyone who froze.
 */
internal class FreezeScene(
    private val kit: Kit,
    song: Song,
    part: Part,
    private val beats: FloatArray,
    private val round: FreezeRound,
    private val people: Int,
    seed: Int,
) : GameRound {
    private class Drop(var at: Vec2, var velocity: Vec2, val size: Float, val tint: Int, var age: Float = 0f)

    private class Shout(val text: String, val at: Vec2, var age: Float = 0f)

    private val run = SongRun(kit, song, part)
    private val random = Random(seed + 1)
    private val hud = Hud(kit, FreezeRound.STARS)
    private val drops = mutableListOf<Drop>()
    private val shouts = mutableListOf<Shout>()
    private val painted = HashMap<Pair<Int, Int>, Vec2>()
    private var players = emptyList<Player>()
    private var clock = 0f
    private var shown = 0f
    private var frozeAt = 0f
    private var place: Vec2? = null
    private var won: Int? = null
    private var endedAt = Float.NaN

    override val colour: Float get() = shown
    override val stars: Int? get() = won.takeIf { clock - endedAt > END_S }

    override fun update(dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long) {
        clock += dt
        run.update(dt)
        this.players = players
        round.update(dt, players).forEach(::happen)
        if (fresh && !round.freezing) paint(players)
        shown += (round.colour - shown) * min(1f, dt * 3f)
        animate(dt)
    }

    override fun pause() = run.pause()

    // A freeze keeps the music off.
    override fun resume() {
        if (!round.freezing) run.resume()
    }

    override fun release() = run.stop()

    private fun happen(event: Happening) {
        when (event) {
            is Happening.Freeze -> {
                run.pause()
                frozeAt = clock
                kit.sounds.play(Sfx.CYMBAL)
                kit.voice.say(Line.FREEZE, matters = true)
            }
            is Happening.Frozen -> frozen(event)
            is Happening.TooLate -> kit.sounds.play(if (event.costsHeart) Sfx.INK else Sfx.MISS, 0.6f)
            is Happening.Dance -> {
                run.resume()
                kit.sounds.play(Sfx.GO, 0.4f)
                kit.voice.say(Line.DANCE)
            }
            is Happening.Over -> {
                won = event.stars
                endedAt = clock
                run.stop()
                kit.sounds.play(Sfx.KASPLASH)
            }
        }
    }

    private fun frozen(event: Happening.Frozen) {
        val player = players.firstOrNull { it.slot == event.slot } ?: return
        val body = player.body
        for (hand in player.hands) splash(hand.at, body.scale * 1.2f)
        kit.paint.splat(body.shoulders, body.scale * 3f, random.nextFloat() * 6f)
        kit.sounds.play(Sfx.STAR, 0.8f, 1f + 0.3f * event.quick)
        if (random.nextInt(2) == 0) kit.voice.praise(random.nextInt(100))
        val above = body.shoulders - Vec2(0f, body.scale * 2.1f)
        shouts += Shout(kit.words[random.nextInt(kit.words.size)], Vec2(above.x.coerceIn(0.2f, Stage.WIDTH - 0.2f), above.y.coerceIn(0.24f, 0.8f)))
    }

    /** Dancing hands leave paint as they go, so that dancing is answered at once. */
    private fun paint(players: List<Player>) {
        for (player in players) for (hand in player.hands) {
            val key = player.slot to hand.side.ordinal
            val last = painted.getOrPut(key) { hand.at }
            if ((hand.at - last).length < player.body.scale * PAINT_EVERY) continue
            painted[key] = hand.at
            splash(hand.at, player.body.scale * 0.8f)
        }
    }

    private fun splash(at: Vec2, scale: Float) {
        kit.paint.splat(at, scale * 1.3f, random.nextFloat() * 6f)
        repeat(6) {
            val a = random.nextFloat() * 2 * PI
            val out = Vec2(cos(a).toFloat(), sin(a).toFloat()) * (0.15f + 0.4f * random.nextFloat())
            drops += Drop(at, out, scale * (0.05f + 0.07f * random.nextFloat()), Tokens.PAINT[random.nextInt(6)])
        }
    }

    private fun animate(dt: Float) {
        shouts.forEach { it.age += dt }
        shouts.removeAll { it.age > SHOUT_S }
        for (d in drops) {
            d.age += dt
            d.velocity = d.velocity + Vec2(0f, 1.5f * dt)
            d.at = d.at + d.velocity * dt
        }
        drops.removeAll { it.age > 0.7f }
    }

    override fun draw(players: List<Player>) {
        drawHero(players)
        if (round.freezing) for (player in players) if (round.frozen.getOrElse(player.slot) { false }) sparkle(player)
        for (d in drops) kit.painter.disc(d.at, d.size + 0.003f, Tokens.INK)
        for (d in drops) kit.painter.disc(d.at, d.size, d.tint)
        for (player in players) for (hand in player.hands) kit.painter.hand(hand.side, hand.at, player.body.scale * 0.22f)
        for (s in shouts) {
            val size = 0.15f * pop(s.age) * min(1f, (SHOUT_S - s.age) * 6f)
            kit.painter.burst(s.at, size, Tokens.GOOD, turn = 0.2f)
            kit.say(s.text, s.at, size * 0.72f)
        }
        hud.draw(round.score, round.colour, shown, round.toCome, round.hearts)
    }

    /** Dancing on the beat while the music plays; big, in the pose, while it is stopped. */
    private fun drawHero(players: List<Player>) {
        val at = place(players)
        val small = if (people > 1) HEIGHT_OF_MORE else HEIGHT
        val wanted = round.pose
        if (round.freezing && wanted != null) {
            val size = small * FROZEN_GROWS * pop(clock - frozeAt, 0.25f)
            // Kept inside the picture, and the ring short of the player beside it.
            val middle = Vec2(at.x.coerceIn(size * BURST + EDGE, Stage.WIDTH - size * BURST - EDGE), at.y)
            kit.painter.burst(middle + Vec2(0f, size * 0.1f), size * BURST, Tokens.GOOD, 14, clock * 0.2f)
            kit.painter.ring(middle + Vec2(0f, size * 0.1f), size * BURST, 0.016f, Tokens.INK, round.window)
            kit.figure.draw(kit, kit.hero(0), bodyOf(wanted), middle, size)
            return
        }
        val (index, phase) = beat()
        val pose = between(DANCE[index % DANCE.size], DANCE[(index + 1) % DANCE.size], min(1f, phase * 1.3f))
        kit.figure.draw(kit, kit.hero(0), bodyOf(pose), at, small, Vec2(pose.lean, 0.1f * sin(phase * PI.toFloat())))
    }

    /** Which beat of the song is heard now and how far into it; steady half seconds without beats. */
    private fun beat(): Pair<Int, Float> {
        val now = run.time
        val i = beats.indexOfLast { it <= now }
        if (i < 0 || i + 1 >= beats.size) return (now * 2).toInt() to (now * 2) % 1f
        return i to ((now - beats[i]) / (beats[i + 1] - beats[i])).coerceIn(0f, 1f)
    }

    /** Stars turning round someone frozen in the pose. */
    private fun sparkle(player: Player) {
        val body = player.body
        val middle = body.shoulders + Vec2(0f, body.scale * 0.6f)
        repeat(5) { i ->
            val a = clock * 1.5f + i * 2 * PI.toFloat() / 5
            val at = middle + Vec2(cos(a) * body.scale * 2.2f, sin(a) * body.scale * 1.8f)
            kit.painter.star(at, body.scale * 0.22f, Tokens.PAINT[(i + 4) % Tokens.PAINT.size])
        }
    }

    /** Beside one player, between more; it stays where it is once chosen. */
    private fun place(players: List<Player>): Vec2 {
        place?.let { return it }
        val x = when {
            people > 1 -> Stage.WIDTH / 2
            players.isEmpty() -> return Vec2(SIDE, MIDDLE)
            players[0].body.shoulders.x >= Stage.WIDTH / 2 -> SIDE
            else -> Stage.WIDTH - SIDE
        }
        return Vec2(x, MIDDLE).also { place = it }
    }

    private companion object {
        const val END_S = 2f
        const val SHOUT_S = 0.8f
        const val HEIGHT = 0.40f
        const val HEIGHT_OF_MORE = 0.27f
        const val FROZEN_GROWS = 1.1f
        const val BURST = 0.7f
        const val EDGE = 0.04f
        const val SIDE = 0.34f
        const val MIDDLE = 0.5f

        /** In shoulder widths. */
        const val PAINT_EVERY = 0.8f
        val DANCE = listOf(Shape.STAR.pose, Shape.STRONG.pose, Shape.ROCKET.pose, Shape.SCARECROW.pose)

        fun between(a: Pose, b: Pose, t: Float): Pose {
            fun mix(x: Float, y: Float) = x + (y - x) * t
            fun arm(p: Arm, q: Arm) = Arm(mix(p.upper, q.upper), mix(p.fore, q.fore))
            return Pose(arm(a.left, b.left), arm(a.right, b.right), mix(a.lean, b.lean))
        }
    }
}
