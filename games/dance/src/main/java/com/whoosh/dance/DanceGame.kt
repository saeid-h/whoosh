package com.whoosh.dance

import com.whoosh.audio.Song
import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Point
import com.whoosh.game.Vec2
import com.whoosh.ui.Game
import com.whoosh.ui.GameRound
import com.whoosh.ui.Hero
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import kotlin.random.Random

class DanceGame : Game {
    override val title = R.string.dance_title
    override val needsSong get() = true
    override val colour = Tokens.PAINT[3]

    override fun drawCard(kit: Kit, at: Vec2, size: Float, time: Float) {
        kit.painter.burst(at, size * 1.15f, colour, turn = time * 0.15f)
        val pose = Move.WAVE.at(time * 1.6f)
        kit.figure.draw(kit, Hero.LION, bodyOf(pose), at + Vec2(0f, size * 0.1f), size * 1.15f, swayOf(pose))
    }

    override fun start(kit: Kit, level: Level, people: Int, seed: Int, song: Song?): GameRound {
        val chosen = checkNotNull(song)
        val map = checkNotNull(kit.shelf.beats(chosen))
        val part = map.part(Dance.LENGTH_S)
        val beats = map.beats.filter { it >= part.from + Dance.LEAD_IN && it <= part.to - 1f }
        val round = DanceRound(Dance.plan(beats, level, people, Random(seed)), level, people)
        return DanceScene(kit, chosen, part, round, people, seed)
    }

    override fun release() = Unit
}

internal fun swayOf(pose: Pose) = Vec2(pose.lean, pose.bob)

/** A body in [pose], in shoulder widths from between the shoulders, for a figure to copy. */
internal fun bodyOf(pose: Pose): Body {
    val points = MutableList(Joint.COUNT) { Point(Vec2(0f, 0f), 1f) }
    fun put(joint: Int, at: Vec2) {
        points[joint] = Point(at, 1f)
    }
    val tip = pose.lean * 0.8f
    put(Joint.NOSE, Vec2(tip, -0.82f))
    put(Joint.LEFT_EAR, Vec2(tip - 0.3f, -0.9f - tip * 0.5f))
    put(Joint.RIGHT_EAR, Vec2(tip + 0.3f, -0.9f + tip * 0.5f))
    put(Joint.LEFT_SHOULDER, Vec2(-0.5f, 0f))
    put(Joint.RIGHT_SHOULDER, Vec2(0.5f, 0f))
    put(Joint.LEFT_HIP, Vec2(-0.35f, 1.45f))
    put(Joint.RIGHT_HIP, Vec2(0.35f, 1.45f))
    arm(::put, Vec2(-0.5f, 0f), pose.left, -1f, Joint.LEFT_ELBOW, Joint.LEFT_WRIST)
    arm(::put, Vec2(0.5f, 0f), pose.right, 1f, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST)
    return Body(points)
}

/** Elbows bend outwards when the hand is near. */
private fun arm(put: (Int, Vec2) -> Unit, shoulder: Vec2, hand: Vec2, side: Float, elbow: Int, wrist: Int) {
    val way = hand - shoulder
    val bend = (ARM * ARM - way.length * way.length).coerceAtLeast(0f) * 0.22f
    put(elbow, shoulder + way * 0.5f + Vec2(side * bend, bend * 0.5f))
    put(wrist, hand)
}

private const val ARM = 1.45f
