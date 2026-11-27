package com.whoosh.play

import com.whoosh.audio.Line
import com.whoosh.audio.Mood
import com.whoosh.audio.Sfx
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.ui.GameRound
import com.whoosh.ui.HoldTimer
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.pop
import kotlin.math.ceil
import kotlin.math.sin

/** Waits until everyone is in their place and still, then counts down. */
class StepIn(private val plan: Plan) : Screen {
    private val people = plan.people
    private var ready = 0f
    private var count = 0f
    private var ticked = 4
    private var framed = false
    private var age = 0f
    private var songReady = true
    private var helped = 0f

    override val lively get() = true

    override val colour: Float get() = (1f - count / COUNT_S).coerceIn(0f, 1f)

    override fun enter(hand: Stagehand) {
        hand.kit.paint.clear()
        hand.setPeople(people)
        // However a party got here, its players 3 and 4 wear heroes of their own.
        if (people == PARTY) hand.progress.dressParty(PARTY)
        // A party picks no heroes, so nobody has asked yet for the phone to be turned round.
        hand.kit.voice.say(if (people == PARTY) Line.TURN_PHONE else Line.STEP_IN)
        hand.music(if (plan.song != null) null else if (plan.level == Level.KID) Mood.KID else Mood.HERO)
        plan.song?.let(hand.kit.shelf::prepare)
    }

    override fun update(
        hand: Stagehand, dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long, tap: Vec2?,
    ) {
        age += dt
        // Someone has been waiting without being seen: help them.
        if (count == 0f && ready == 0f && age > helped + HELP_S) {
            helped = age
            hand.kit.voice.say(if (hand.dark()) Line.MORE_LIGHT else if (players.isEmpty()) Line.STEP_IN else Line.STEP_BACK)
        }
        // A party starts with whoever is there; others may join during the round.
        val enough = if (people == PARTY) players.isNotEmpty() else players.size == people
        val all = enough && players.all { it.hands.isNotEmpty() }
        val song = plan.song
        if (song != null && hand.kit.shelf.hopeless(song)) return hand.go(PickSong(plan))
        songReady = song == null || hand.kit.shelf.beats(song) != null
        ready = if (all && songReady) ready + dt else 0f
        if (ready > FRAME_S && !framed) {
            framed = true
            hand.frameAgain()
        }
        // Once counting it goes on; a hand out of sight for a moment must not restart it.
        if (ready > READY_S || count > 0f) count += dt
        val left = ceil(COUNT_S - count).toInt()
        if (count > 0f && left < ticked && left in 1..3) {
            ticked = left
            hand.kit.sounds.play(Sfx.TICK)
            hand.kit.voice.say(listOf(Line.ONE, Line.TWO, Line.THREE)[left - 1], matters = true)
        }
        if (count >= COUNT_S) {
            hand.kit.sounds.play(Sfx.GO)
            hand.kit.voice.say(Line.GO, matters = true)
            hand.go(Playing(plan))
        }
    }

    override fun draw(hand: Stagehand, players: List<Player>) {
        val painter = hand.kit.painter
        for (slot in 0 until people) {
            val here = players.any { it.slot == slot }
            val at = Vec2(Stage.WIDTH * (slot + 0.5f) / people, 0.9f)
            val tint = if (!here) Tokens.QUIET else Tokens.player(slot)
            val grow = 1f + if (here) 0f else 0.08f * sin(age * 5f)
            painter.ring(at, 0.16f * grow, 0.045f, Tokens.INK)
            painter.ring(at, 0.16f * grow, 0.028f, tint)
        }
        if (people > 1 && players.isEmpty()) drawTurnPhone(hand, age)
        // Finding the beats of a new song takes a few seconds.
        if (!songReady) PickSong.record(hand, Vec2(Stage.WIDTH / 2, 0.4f), 0.16f, Tokens.GOOD, age * 2)
        drawHands(painter, players)
        if (count > 0f) {
            val left = ceil(COUNT_S - count).toInt()
            val middle = Vec2(Stage.WIDTH / 2, 0.4f)
            val size = 0.26f * pop(count - (COUNT_S - left), 0.3f)
            painter.burst(middle, size, Tokens.GOOD, turn = left * 0.4f)
            hand.kit.say(left.toString(), middle, size * 1.1f)
        }
    }

    private companion object {
        const val HELP_S = 6f
        const val FRAME_S = 0.3f
        const val READY_S = 1.2f
        const val COUNT_S = 3f
    }
}

/** A round, with a pause that takes a deliberate hold. */
class Playing(private val plan: Plan) : Screen {
    private var round: GameRound? = null
    private var paused = false
    private val pause = HoldTimer(Tokens.PAUSE_HOLD_S)
    private val resume = HoldTimer()
    private val home = HoldTimer()
    private val absence = Absence(plan.people)

    override val lively get() = true

    override val colour: Float get() = round?.colour ?: 0f

    override fun targets() = if (paused) WHEN_PAUSED else PLAYING

    override fun enter(hand: Stagehand) {
        hand.kit.paint.clear()
        round = plan.game.start(hand.kit, plan.level, plan.people, System.nanoTime().toInt(), plan.song)
    }

    override fun update(
        hand: Stagehand, dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long, tap: Vec2?,
    ) {
        val hands = players.flatMap { p -> p.hands.map { it.at } }
        fun hit(at: Vec2, radius: Float) = tap != null && (tap - at).length < radius
        if (paused) {
            if (resume.update(dt, hands, RESUME, Tokens.TARGET) || hit(RESUME, Tokens.TARGET)) {
                hand.kit.sounds.play(Sfx.CHOOSE)
                paused = false
                round?.resume()
            }
            if (home.update(dt, hands, HOME, Tokens.TARGET) || hit(HOME, Tokens.TARGET)) {
                hand.kit.sounds.play(Sfx.CHOOSE)
                hand.go(Hub())
            }
            return
        }
        if (pause.update(dt, hands, CORNER, CORNER_SIZE) || hit(CORNER, CORNER_SIZE * 1.3f)) {
            hand.kit.sounds.play(Sfx.CHOOSE)
            paused = true
            hand.kit.voice.say(Line.PAUSED)
            round?.pause()
            return
        }
        val playing = round ?: return
        absence.update(dt, players)
        playing.update(dt, inRound(players), fresh, timeNs)
        playing.stars?.let { hand.go(Result(plan, it)) }
    }

    /**
     * When the number of players changes, the old camera's last picture is shown until the new camera
     * sends its first, and it may hold a player the round has no room for.
     */
    private fun inRound(players: List<Player>) = players.filter { it.slot < plan.people }

    override fun draw(hand: Stagehand, players: List<Player>) {
        round?.draw(inRound(players))
        val painter = hand.kit.painter
        if (paused) return drawPaused(hand, players)
        // A party comes and goes as it likes: nobody is called back.
        if (plan.people != PARTY) for ((slot, at) in absence.missing()) drawComeBack(hand, at, Tokens.player(slot))
        painter.disc(CORNER, 0.05f, Tokens.INK)
        for (x in listOf(-0.016f, 0.016f)) painter.rect(CORNER.x + x - 0.008f, CORNER.y - 0.022f, 0.016f, 0.044f, Tokens.PAPER)
        if (pause.part > 0f) painter.ring(CORNER, 0.062f, 0.016f, Tokens.GOOD, pause.part)
    }

    override fun leave() {
        round?.release()
        round = null
    }

    /** A see-through figure in the player's colour, breathing where they were: their place waits. */
    private fun drawComeBack(hand: Stagehand, shoulders: Vec2, colour: Int) {
        val painter = hand.kit.painter
        val faint = (colour and 0x00FFFFFF) or 0x99000000.toInt()
        val grow = 1f + 0.08f * kotlin.math.sin(hand.now * 4f)
        painter.disc(shoulders - Vec2(0f, 0.12f * grow), 0.06f * grow, faint)
        painter.stick(shoulders, shoulders + Vec2(0f, 0.28f * grow), 0.11f * grow, faint)
        painter.ring(shoulders + Vec2(0f, 0.06f), 0.24f * grow, 0.012f, Tokens.PAPER)
    }

    private fun drawPaused(hand: Stagehand, players: List<Player>) {
        val painter = hand.kit.painter
        painter.rect(0f, 0f, Stage.WIDTH, 1f, 0xB017131F.toInt())
        for ((at, tint, timer) in listOf(
            Triple(RESUME, Tokens.PAINT[3], resume), Triple(HOME, Tokens.PAINT[4], home),
        )) {
            painter.disc(at, Tokens.TARGET + 0.012f, Tokens.INK)
            painter.disc(at, Tokens.TARGET, tint)
            if (timer.part > 0f) painter.ring(at, Tokens.TARGET * 1.2f, 0.02f, Tokens.GOOD, timer.part)
        }
        painter.triangle(RESUME + Vec2(-0.045f, -0.07f), RESUME + Vec2(0.08f, 0f), RESUME + Vec2(-0.045f, 0.07f), Tokens.PAPER)
        painter.triangle(HOME + Vec2(-0.085f, -0.005f), HOME + Vec2(0.085f, -0.005f), HOME + Vec2(0f, -0.085f), Tokens.PAPER)
        painter.rect(HOME.x - 0.055f, HOME.y - 0.01f, 0.11f, 0.075f, Tokens.PAPER)
        drawHands(painter, players)
    }

    private companion object {
        val CORNER = Vec2(Stage.WIDTH / 2, 0.925f)
        const val CORNER_SIZE = 0.075f
        val RESUME = Vec2(Stage.WIDTH / 2 - 0.26f, 0.45f)
        val HOME = Vec2(Stage.WIDTH / 2 + 0.26f, 0.45f)

        // Red on the remote: the stage's ink-dark button vanished against the phone's dark screen.
        val PLAYING = listOf(Target(CORNER, CORNER_SIZE, Tokens.PAINT[0], PAUSE_SIGN))
        val WHEN_PAUSED = listOf(
            Target(RESUME, Tokens.TARGET, Tokens.PAINT[3], NEXT_SIGN),
            Target(HOME, Tokens.TARGET, Tokens.PAINT[4], HOME_SIGN),
        )
    }
}
