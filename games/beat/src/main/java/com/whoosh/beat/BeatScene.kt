package com.whoosh.beat

import android.os.SystemClock
import com.whoosh.audio.BeatMap
import com.whoosh.audio.Line
import com.whoosh.audio.Sfx
import com.whoosh.audio.Song
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.render.Painter
import com.whoosh.ui.GameRound
import com.whoosh.ui.Hud
import com.whoosh.ui.Kit
import com.whoosh.ui.Ribbon
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.pop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Shows a [BeatRound] along its song. */
internal class BeatScene(
    private val kit: Kit,
    private val song: Song,
    private val map: BeatMap,
    private val part: Part,
    private val round: BeatRound,
    level: Level,
    seed: Int,
) : GameRound {
    private class Pop(val at: Vec2, val size: Float, val tint: Int, val big: Boolean, var age: Float = 0f)

    private class Drop(var at: Vec2, var velocity: Vec2, val size: Float, val tint: Int, var age: Float = 0f)

    private class Shout(val text: String, val at: Vec2, val size: Float, var age: Float = 0f)

    private val random = Random(seed + 1)
    private val hud = Hud(kit, BeatRound.STARS)
    private val lead = if (level == Level.KID) 1.9f else 1.3f
    private val pops = mutableListOf<Pop>()
    private val drops = mutableListOf<Drop>()
    private val shouts = mutableListOf<Shout>()
    private val ribbons = HashMap<Pair<Int, Side>, Ribbon>()
    private var clock = 0f
    private var songTime = part.from
    private var shown = 0f
    private var perfect = 0
    private var met = Float.NaN
    private var silent = 0f
    private var heard = false
    private var paused = false
    private var won: Int? = null
    private var endedAt = Float.NaN

    init {
        kit.deck.start(song, part.from)
    }

    override val colour: Float get() = shown
    override val stars: Int? get() = won.takeIf { clock - endedAt > END_S }

    override fun update(dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long) {
        clock += dt
        val now = System.nanoTime()
        val playing = kit.deck.at(now)
        if (playing != null) {
            songTime = playing
            heard = true
            silent = 0f
        } else if (heard && !paused) {
            // The song ran out, or another app took the sound: the round must still end.
            silent += dt
        }
        if (fresh) {
            follow(players)
            judge(players, timeNs, now)
        }
        shown += (round.colour - shown) * min(1f, dt * 3f)
        animate(dt)
    }

    private fun judge(players: List<Player>, timeNs: Long, now: Long) {
        // Pictures are stamped by the clock that counts sleep; the song by the one that does not.
        val seenAt = timeNs - (SystemClock.elapsedRealtimeNanos() - now)
        val then = when {
            silent > SILENT_S -> part.to + 1f
            else -> kit.deck.at(seenAt) ?: return
        }
        round.update(then - kit.delayS(), players).forEach { happen(it, players) }
    }

    override fun pause() {
        paused = true
        kit.deck.pause()
    }

    override fun resume() {
        paused = false
        kit.deck.resume()
    }

    override fun release() {
        kit.deck.stop()
    }

    private fun happen(event: BeatEvent, players: List<Player>) {
        when (event) {
            is BeatEvent.Hit -> hit(event, players)
            is BeatEvent.Missed -> perfect = 0
            is BeatEvent.LostHeart -> kit.sounds.play(Sfx.INK, 0.6f)
            is BeatEvent.Over -> {
                won = event.stars
                endedAt = clock
                kit.deck.stop()
                kit.sounds.play(Sfx.SUPER)
            }
        }
    }

    private fun hit(event: BeatEvent.Hit, players: List<Player>) {
        val note = event.note
        val player = players.firstOrNull { it.slot == note.slot } ?: return
        val (at, size) = round.target(note, players) ?: return
        val tint = if (note.boom) Tokens.PAINT[5] else if (note.shared) playerTint(note.slot) else tintOf(note.side)
        if (note.shared) meet(note, at, size)
        pops += Pop(at, size, tint, note.boom)
        kit.paint.splat(at, size * (if (note.boom) 2.6f else 1.7f), random.nextFloat() * 6f)
        repeat(if (note.boom) 14 else 8) {
            val a = random.nextFloat() * 2 * PI
            val out = Vec2(cos(a).toFloat(), sin(a).toFloat()) * (0.2f + 0.5f * random.nextFloat())
            drops += Drop(at, out, size * (0.06f + 0.10f * random.nextFloat()), Tokens.PAINT[random.nextInt(6)])
        }
        when {
            note.boom -> kit.sounds.play(Sfx.BOOM)
            note.shared -> kit.sounds.play(Sfx.THUD, 1f, if (note.slot == 0) 0.8f else 1f)
            note.spot == Spot.LEFT_HIGH || note.spot == Spot.RIGHT_HIGH -> kit.sounds.play(Sfx.CYMBAL, 0.7f)
            else -> kit.sounds.play(Sfx.DRUM, 0.9f, if (note.side == Side.LEFT) 0.9f else 1.15f)
        }
        perfect = if (event.perfect) perfect + 1 else 0
        if (note.boom && note.side == Side.RIGHT) {
            kit.voice.say(Line.BOOM)
            shout(kit.words[1], player.body.shoulders - Vec2(0f, player.body.scale * 1.2f), 0.2f)
        } else if (perfect > 0 && perfect % STREAK == 0) {
            kit.voice.praise(random.nextInt(100))
            shout(kit.words[random.nextInt(kit.words.size)], at, 0.15f)
        }
    }

    /** The second of two players to hit the shared drum sets it off. */
    private fun meet(note: Note, at: Vec2, size: Float) {
        if (met == note.time) {
            kit.sounds.play(Sfx.BOOM)
            kit.voice.say(Line.BOOM)
            pops += Pop(at, size, Tokens.GOOD, true)
            kit.paint.splat(at, size * 2.2f, random.nextFloat() * 6f)
            shout(kit.words[1], at, 0.2f)
        }
        met = note.time
    }

    private fun shout(text: String, at: Vec2, size: Float) {
        val x = at.x.coerceIn(size * 1.2f, Stage.WIDTH - size * 1.2f)
        shouts += Shout(text, Vec2(x, at.y.coerceIn(0.24f, 0.8f)), size)
    }

    private fun follow(players: List<Player>) {
        for (player in players) for (side in Side.entries) {
            val at = (if (side == Side.LEFT) player.left else player.right)?.at
            ribbons.getOrPut(player.slot to side) { Ribbon(0.16f) }.follow(at, clock)
        }
    }

    private fun animate(dt: Float) {
        pops.forEach { it.age += dt }
        pops.removeAll { it.age > 0.4f }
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
        drawCrowd()
        for (note in round.pending.asReversed()) drawPad(note, players)
        for (p in pops) {
            val grow = 1f + p.age * (if (p.big) 5f else 3.2f)
            kit.painter.ring(p.at, p.size * grow, p.size * 0.5f * (1f - p.age / 0.4f), p.tint)
        }
        for (d in drops) kit.painter.disc(d.at, d.size + 0.003f, Tokens.INK)
        for (d in drops) kit.painter.disc(d.at, d.size, d.tint)
        drawHands(players)
        for (s in shouts) {
            val size = s.size * pop(s.age) * min(1f, (SHOUT_S - s.age) * 6f)
            kit.painter.burst(s.at, size, Tokens.GOOD, turn = 0.2f)
            kit.say(s.text, s.at, size * 0.72f)
        }
        val left = ((part.to - songTime) / (part.to - part.from)).coerceIn(0f, 1f)
        hud.draw(round.score, round.colour, shown, left, round.hearts)
    }

    /** The ring closes on the pad exactly on the beat. */
    private fun drawPad(note: Note, players: List<Player>) {
        val until = note.time - songTime
        if (until > lead) return
        val (at, size) = round.target(note, players) ?: return
        val come = pop(lead - until, 0.2f)
        if (note.shared && players.size == 2) return drawShared(note, players, at, size * 0.8f * come, until)
        val radius = size * 0.62f
        val tint = tintOf(note.side)
        if (note.boom) kit.painter.burst(at, radius * 1.7f * come, Tokens.PAINT[5], 10, clock * 2f)
        drum(kit, at, radius * come, tint, note.side == Side.RIGHT)
        if (until > 0f) {
            val ring = radius * (1.05f + 1.9f * until / lead)
            kit.painter.ring(at, ring, 0.020f, Tokens.INK)
            kit.painter.ring(at, ring, 0.011f, tint)
        }
    }

    /** One half for each player; a half that has been hit is gone. */
    private fun drawShared(note: Note, players: List<Player>, at: Vec2, radius: Float, until: Float) {
        // Whoever came back late may stand on the other side.
        val side = if (players.first { it.slot == note.slot }.body.shoulders.x < at.x) -1f else 1f
        val p = kit.painter
        val ring = radius * (1.05f + 0.8f * (until / lead).coerceAtLeast(0f))
        half(p, at, ring + 0.010f, ring - 0.010f, side, Tokens.INK)
        half(p, at, ring + 0.005f, ring - 0.005f, side, playerTint(note.slot))
        half(p, at, radius * 1.05f, 0f, side, Tokens.INK)
        half(p, at, radius * 0.97f, 0f, side, playerTint(note.slot))
        half(p, at, radius * 0.66f, 0f, side, Tokens.PAPER)
        half(p, at, radius * 0.30f, 0f, side, playerTint(note.slot))
    }

    private fun half(p: Painter, at: Vec2, outer: Float, inner: Float, side: Float, colour: Int) {
        for (i in 0 until HALF) {
            val (a, b) = listOf(i, i + 1).map {
                val turn = PI.toFloat() * it / HALF
                Vec2(sin(turn) * side, -cos(turn))
            }
            p.triangle(at + a * inner, at + a * outer, at + b * outer, colour)
            p.triangle(at + a * inner, at + b * outer, at + b * inner, colour)
        }
    }

    private fun playerTint(slot: Int) = if (slot == 0) Tokens.P1 else Tokens.P2

    /** Blot's helpers at the front, bouncing to the beat. */
    private fun drawCrowd() {
        val next = map.beats.indexOfFirst { it > songTime }
        val phase = if (next <= 0) 0f else (songTime - map.beats[next - 1]) / (map.beats[next] - map.beats[next - 1])
        val hop = abs(sin(phase * PI.toFloat()))
        for (i in 0 until CROWD) {
            val x = (i + 0.5f) * Stage.WIDTH / CROWD
            // The middle belongs to the pause button.
            if (abs(x - Stage.WIDTH / 2) < 0.14f) continue
            val r = 0.045f + 0.012f * ((i * 7) % 3)
            val y = 1.01f - r * 0.4f - 0.035f * if (i % 2 == 0) hop else 1 - hop
            kit.painter.disc(Vec2(x, y), r, Tokens.INK)
            for (side in listOf(-0.35f, 0.35f)) {
                kit.painter.disc(Vec2(x + r * side, y - r * 0.2f), r * 0.28f, Tokens.PAPER)
                kit.painter.disc(Vec2(x + r * side, y - r * 0.28f), r * 0.12f, Tokens.INK)
            }
        }
    }

    private fun drawHands(players: List<Player>) {
        for (player in players) for (side in Side.entries) {
            val width = player.body.scale * 0.22f
            ribbons[player.slot to side]?.draw(kit.painter, width, tintOf(side))
            val at = (if (side == Side.LEFT) player.left else player.right)?.at ?: continue
            if (side == Side.LEFT) {
                kit.painter.disc(at, width, Tokens.INK)
                kit.painter.disc(at, width * 0.72f, Tokens.LEFT)
            } else {
                kit.painter.diamond(at, width * 1.3f, Tokens.INK)
                kit.painter.diamond(at, width * 0.95f, Tokens.RIGHT)
            }
        }
    }

    private fun tintOf(side: Side) = if (side == Side.LEFT) Tokens.LEFT else Tokens.RIGHT

    private companion object {
        const val END_S = 1.6f
        const val SHOUT_S = 0.8f
        const val STREAK = 6
        const val SILENT_S = 2f
        const val CROWD = 15
        const val HALF = 24
    }
}
