package com.whoosh.play

import android.os.SystemClock
import android.util.Log
import com.whoosh.game.ClapDetector
import com.whoosh.game.LagMeter
import com.whoosh.game.Player
import com.whoosh.game.Side
import com.whoosh.game.SlashDetector
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.ui.Ribbon
import com.whoosh.ui.Tokens
import com.whoosh.ui.hand

/** For parents: a ribbon and a swing counter on each hand, and the delay test. */
class MirrorScreen(
    private val beep: () -> Unit,
    private val onLag: (LagMeter.Result?) -> Unit,
) : Screen {
    private class Swing {
        val detector = SlashDetector(minSpeed = KID_SPEED)
        val ribbon = Ribbon()
        var count = 0
    }

    private val swings = HashMap<Pair<Int, Side>, Swing>()
    private val clap = ClapDetector()
    private var lag: LagRun? = null
    @Volatile private var zero = false
    @Volatile private var lagWanted = false

    override val lively get() = true

    override var colour = 1f
        private set

    fun toggleColour() {
        colour = if (colour > 0.5f) 0f else 1f
    }

    fun startLagTest() {
        lagWanted = true
    }

    fun resetCounts() {
        zero = true
    }

    override fun enter(hand: Stagehand) {
        hand.kit.paint.clear()
        // The delay test's beeps must be heard.
        hand.music(null)
    }

    override fun update(
        hand: Stagehand, dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long, tap: Vec2?,
    ) {
        if (zero) {
            zero = false
            swings.values.forEach { it.count = 0 }
        }
        if (lagWanted) {
            lagWanted = false
            lag = LagRun(SystemClock.elapsedRealtimeNanos())
        }
        lag?.let(::beat)
        if (!fresh) return
        for (player in players) for (side in Side.entries) {
            val at = if (side == Side.LEFT) player.left else player.right
            val swing = swings.getOrPut(player.slot to side) { Swing() }
            if (swing.detector.update(at, player.body.scale)) swing.count++
            swing.ribbon.follow(at?.at, hand.now)
        }
        clap.update(players.firstOrNull(), timeNs)?.let { lag?.meter?.clap(it) }
    }

    override fun draw(hand: Stagehand, players: List<Player>) {
        val painter = hand.kit.painter
        for (player in players) for (side in Side.entries) {
            val swing = swings[player.slot to side] ?: continue
            val size = player.body.scale
            swing.ribbon.draw(painter, size * 0.24f, if (side == Side.LEFT) Tokens.LEFT else Tokens.RIGHT)
            val at = (if (side == Side.LEFT) player.left else player.right)?.at ?: continue
            painter.hand(side, at, size * 0.24f)
            hand.kit.say(swing.count.toString(), at - Vec2(0f, size * 0.55f), size * 0.5f)
        }
        lag?.let { drawLag(hand, it) }
    }

    private fun beat(run: LagRun) {
        val beat = run.beat()
        if (beat != run.lastBeat && beat in 1..LAG_BEATS) {
            run.lastBeat = beat
            beep()
        }
        if (run.seconds() > LAG_BEATS + 1.5) {
            lag = null
            val result = run.meter.result()
            Log.i("Whoosh.Perf", "lag $result")
            onLag(result)
        }
    }

    private fun drawLag(hand: Stagehand, run: LagRun) {
        val flash = run.beat() >= 1 && run.seconds() - run.beat() < 0.12
        val middle = Vec2(Stage.WIDTH / 2, 0.3f)
        hand.kit.painter.disc(middle, 0.17f, Tokens.INK)
        hand.kit.painter.disc(middle, if (flash) 0.16f else 0.05f, Tokens.RIGHT)
    }

    private class LagRun(private val startNs: Long) {
        var lastBeat = 0

        // The first beats are for getting into the rhythm.
        val meter = LagMeter(List(LAG_BEATS - WARM_UP) { startNs + (it + 1 + WARM_UP) * 1_000_000_000L })

        fun seconds() = (SystemClock.elapsedRealtimeNanos() - startNs) / 1e9

        fun beat() = seconds().toInt()
    }

    private companion object {
        const val KID_SPEED = 1.5f
        const val LAG_BEATS = 14
        const val WARM_UP = 4
    }
}
