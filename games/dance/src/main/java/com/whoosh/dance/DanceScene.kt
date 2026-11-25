package com.whoosh.dance

import com.whoosh.audio.Line
import com.whoosh.audio.Part
import com.whoosh.audio.Sfx
import com.whoosh.audio.Song
import com.whoosh.game.Player
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.ui.GameRound
import com.whoosh.ui.HeroHands
import com.whoosh.ui.Hud
import com.whoosh.ui.Kit
import com.whoosh.ui.SongRun
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.hand
import com.whoosh.ui.pop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Shows a [DanceRound]: the hero who dances, whose turn it is, and the paint. */
internal class DanceScene(
    private val kit: Kit,
    song: Song,
    part: Part,
    private val round: DanceRound,
    private val people: Int,
    seed: Int,
) : GameRound {
    private class Drop(var at: Vec2, var velocity: Vec2, val size: Float, val tint: Int, var age: Float = 0f)

    private class Shout(val text: String, val at: Vec2, val size: Float, var age: Float = 0f)

    private val run = SongRun(kit, song, part)
    private val random = Random(seed + 1)
    private val hud = Hud(kit, DanceRound.STARS)
    private val hands = HeroHands(kit, ribbonS = 0.3f, calls = false)
    private val drops = mutableListOf<Drop>()
    private val shouts = mutableListOf<Shout>()
    private val painted = HashMap<Pair<Int, Boolean>, Vec2>()
    private var players = emptyList<Player>()
    private var clock = 0f
    private var shown = 0f
    private var told: Pair<Doing, Int?>? = null
    private var toldAt = 0f
    private var place: Vec2? = null
    private var won: Int? = null
    private var endedAt = Float.NaN

    override val colour: Float get() = shown
    override val stars: Int? get() = won.takeIf { clock - endedAt > END_S }

    override fun update(dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long) {
        clock += dt
        run.update(dt)
        this.players = players
        tell()
        if (fresh) {
            hands.follow(players, clock)
            if (beat()?.doing == Doing.FREE) paintFreely(players)
            run.heardAt(timeNs)?.let { then -> round.update(then, players).forEach(::happen) }
        }
        shown += (round.colour - shown) * min(1f, dt * 3f)
        animate(dt)
    }

    override fun pause() = run.pause()

    override fun resume() = run.resume()

    override fun release() = run.stop()

    /** The beat that is heard now. */
    private fun beat(): Beat? = round.beats.lastOrNull { it.time <= run.time }

    private fun phase(beat: Beat) = ((run.time - beat.time) / (beat.until - beat.time)).coerceIn(0f, 1f)

    /** Says whose turn it is when that changes. */
    private fun tell() {
        val beat = beat() ?: return
        val now = beat.doing to beat.leader
        if (now == told) return
        told = now
        toldAt = clock
        val line = when (beat.doing) {
            Doing.FREE -> Line.DANCE
            Doing.WATCH -> if (beat.leader == null) Line.WATCH_ME else Line.YOU_LEAD
            Doing.ANSWER -> Line.YOUR_TURN
            Doing.TOGETHER -> Line.TOGETHER
        }
        kit.voice.say(line, matters = true)
        if (beat.doing != Doing.WATCH) kit.sounds.play(Sfx.GO, 0.35f)
    }

    private fun happen(event: DanceEvent) {
        when (event) {
            is DanceEvent.Good -> good(event)
            is DanceEvent.Missed -> Unit
            is DanceEvent.LostHeart -> kit.sounds.play(Sfx.INK, 0.6f)
            is DanceEvent.Over -> {
                won = event.stars
                endedAt = clock
                run.stop()
                kit.sounds.play(Sfx.KASPLASH)
            }
        }
    }

    private fun good(event: DanceEvent.Good) {
        val player = players.firstOrNull { it.slot == event.slot } ?: return
        if (event.free) return
        for (hand in player.hands) splash(hand.at, player.body.scale)
        kit.sounds.play(Sfx.SPLAT, 0.35f, 1.1f + 0.2f * random.nextFloat())
        if (event.good % STREAK == 0) {
            kit.sounds.play(Sfx.COMBO, 0.7f)
            kit.voice.praise(random.nextInt(100))
            shout(kit.words[random.nextInt(kit.words.size)], player.body.shoulders - Vec2(0f, player.body.scale * 1.9f))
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

    /** Every move is answered at once: a hand leaves paint as it goes. */
    private fun paintFreely(players: List<Player>) {
        for (player in players) for (hand in player.hands) {
            val key = player.slot to (hand.side.ordinal == 0)
            val last = painted.getOrPut(key) { hand.at }
            if ((hand.at - last).length < player.body.scale * PAINT_EVERY) continue
            painted[key] = hand.at
            splash(hand.at, player.body.scale * 0.8f)
        }
    }

    private fun shout(text: String, at: Vec2) {
        val x = at.x.coerceIn(0.2f, Stage.WIDTH - 0.2f)
        shouts += Shout(text, Vec2(x, at.y.coerceIn(0.24f, 0.8f)), 0.15f)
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
        val beat = beat()
        drawFloor(beat)
        drawTurn(beat, players)
        drawDancer(beat, players)
        for (d in drops) kit.painter.disc(d.at, d.size + 0.003f, Tokens.INK)
        for (d in drops) kit.painter.disc(d.at, d.size, d.tint)
        drawHands(players)
        for (s in shouts) {
            val size = s.size * pop(s.age) * min(1f, (SHOUT_S - s.age) * 6f)
            kit.painter.burst(s.at, size, Tokens.GOOD, turn = 0.2f)
            kit.say(s.text, s.at, size * 0.72f)
        }
        hud.draw(round.score, round.colour, shown, run.left, round.hearts)
    }

    /** Tiles that take turns on the beat; never all at once, so nothing flashes. */
    private fun drawFloor(beat: Beat?) {
        val step = beat?.let(round.beats::indexOf) ?: 0
        val wide = Stage.WIDTH / TILES
        for (i in 0 until TILES) {
            val lit = beat != null && (i + step) % 4 == 0
            val top = 0.945f - if (lit) 0.02f * (1f - phase(beat!!)) else 0f
            kit.painter.rect(i * wide, top, wide, 1f - top, Tokens.INK)
            kit.painter.rect(
                i * wide + 0.005f, top + 0.005f, wide - 0.01f, 1f - top,
                if (lit) Tokens.PAINT[(i + step) % Tokens.PAINT.size] else Tokens.QUIET,
            )
        }
    }

    /** An arrow over whoever is to dance; while copying, whose turn it is and four dots that count it. */
    private fun drawTurn(beat: Beat?, players: List<Player>) {
        if (beat == null) return
        val hop = 0.025f * (1f - phase(beat))
        for (player in players) {
            if (player.slot !in round.dancers(beat)) continue
            val body = player.body
            // A tall player has no room above the head, and an arrow must not cover a face.
            val above = body.shoulders.y - body.scale * 1.8f
            val up = above < 0.27f
            val middle = Vec2(body.shoulders.x, if (up) body.shoulders.y + body.scale * 0.9f + hop else above - 0.035f - hop)
            val way = if (up) -1f else 1f
            for ((grow, tint) in listOf(1.35f to Tokens.INK, 1f to if (player.slot == 0) Tokens.P1 else Tokens.P2)) {
                kit.painter.triangle(
                    middle + Vec2(-0.045f, -0.03f * way) * grow, middle + Vec2(0.045f, -0.03f * way) * grow,
                    middle + Vec2(0f, 0.035f * way) * grow, tint,
                )
            }
        }
        if (beat.part != Section.COPY) return
        val watching = beat.doing == Doing.WATCH
        val sign = Vec2(Stage.WIDTH / 2 - 0.22f, DOTS)
        if (watching) eyes(sign, pop(clock - toldAt)) else dancer(sign, pop(clock - toldAt))
        val index = round.beats.indexOf(beat) - round.beats.indexOfFirst { it.part == Section.COPY }
        repeat(4) { i ->
            val at = Vec2(Stage.WIDTH / 2 + (i - 1f) * 0.075f, DOTS)
            kit.painter.disc(at, 0.028f, Tokens.INK)
            kit.painter.disc(at, 0.021f, if (i > index % 4) Tokens.PAPER else if (watching) Tokens.PAINT[4] else Tokens.PAINT[3])
        }
    }

    private fun drawDancer(beat: Beat?, players: List<Player>) {
        val at = place(players)
        val on = beat != null && (beat.doing == Doing.TOGETHER || (beat.doing == Doing.WATCH && beat.leader == null))
        val leader = beat?.leader?.takeIf { beat.doing == Doing.WATCH }
        val height = if (people > 1) HEIGHT_OF_TWO else HEIGHT
        val size = height * if (on) 1f else 0.86f
        if (on) kit.painter.burst(at + Vec2(0f, 0.03f), height * 0.72f, Tokens.GOOD, 12, clock * 0.3f)
        // Resting, the hero claps along; freely, they dance whatever they like.
        val pose = when {
            beat == null -> Move.FLAP.at(clock * 1.5f)
            on || beat.doing == Doing.FREE -> {
                val move = if (beat.doing == Doing.FREE) FREE[(round.beats.indexOf(beat) / 4) % FREE.size] else beat.move!!
                val into = if (beat.doing == Doing.FREE) round.beats.indexOf(beat) % 4 else beat.into
                move.at(into + ease(phase(beat)))
            }
            else -> nod(phase(beat))
        }
        kit.figure.draw(kit, kit.hero(leader ?: 0), bodyOf(pose), at, size, swayOf(pose))
    }

    /** Look here. */
    private fun eyes(at: Vec2, size: Float) {
        for (x in listOf(-0.04f, 0.04f)) {
            kit.painter.disc(at + Vec2(x, 0f) * size, 0.042f * size, Tokens.INK)
            kit.painter.disc(at + Vec2(x, 0f) * size, 0.034f * size, Tokens.PAPER)
            kit.painter.disc(at + Vec2(x, 0.012f) * size, 0.017f * size, Tokens.INK)
        }
    }

    /** Now you. */
    private fun dancer(at: Vec2, size: Float) {
        for ((grow, tint) in listOf(0.02f to Tokens.INK, 0f to Tokens.PAINT[3])) {
            kit.painter.disc(at - Vec2(0f, 0.04f) * size, 0.020f * size + grow / 2, tint)
            kit.painter.stick(at, at + Vec2(0f, 0.04f) * size, 0.024f * size + grow, tint)
            for (x in listOf(-0.055f, 0.055f)) kit.painter.stick(at, at + Vec2(x, -0.045f) * size, 0.014f * size + grow, tint)
        }
    }

    /** Beside one player, between two; it stays where it is once chosen. */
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

    private fun drawHands(players: List<Player>) {
        fun width(player: Player) = player.body.scale * 0.22f
        hands.draw(players, clock, ::width)
        for (player in players) for (hand in player.hands) kit.painter.hand(hand.side, hand.at, width(player))
    }

    private companion object {
        const val END_S = 2f
        const val SHOUT_S = 0.8f
        const val STREAK = 8
        const val TILES = 12
        const val HEIGHT = 0.40f

        /** Between two players there is less room. */
        const val HEIGHT_OF_TWO = 0.27f
        const val SIDE = 0.34f
        const val MIDDLE = 0.50f
        const val DOTS = 0.165f

        /** In shoulder widths. */
        const val PAINT_EVERY = 0.8f
        val FREE = listOf(Move.FLAP, Move.WAVE, Move.PUMP, Move.SWING)

        /** Gets there a little before the beat and waits: clearer to copy than an even swing. */
        fun ease(t: Float) = min(1f, t * 1.15f)

        fun nod(t: Float) = Pose(Vec2(-0.55f, 0.75f), Vec2(0.55f, 0.75f), 0f, 0.10f * abs(sin(t * PI.toFloat())))
    }
}
