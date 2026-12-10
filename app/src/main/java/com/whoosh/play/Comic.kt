package com.whoosh.play

import android.opengl.GLES30
import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Stage
import com.whoosh.game.Vec2
import com.whoosh.ui.Hero
import com.whoosh.ui.HeroFigure
import com.whoosh.ui.Kit
import com.whoosh.ui.Tokens
import com.whoosh.ui.burst
import com.whoosh.ui.star
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The eight pictures of the story, drawn live. Colour comes in from the left as stars are won. */
class Comic(private val figure: HeroFigure, private val words: List<String>) {
    /** [width] in stage units; a picture is 8:5. */
    fun draw(kit: Kit, picture: Int, at: Vec2, width: Float, colour: Float, time: Float) {
        val height = width * RATIO
        val left = at.x - width / 2
        val top = at.y - height / 2
        kit.painter.rect(left - 0.012f, top - 0.012f, width + 0.024f, height + 0.024f, Tokens.INK)
        kit.painter.rect(left, top, width, height, Tokens.PAPER)
        kit.painter.flush()
        if (colour < 1f) part(kit, picture, at, width, time, left + width * colour, left + width, 1f)
        if (colour > 0f) part(kit, picture, at, width, time, left, left + width * colour, 0f)
        if (colour > 0f && colour < 1f) kit.painter.rect(left + width * colour - 0.003f, top, 0.006f, height, Tokens.INK)
        kit.painter.flush()
    }

    private fun part(kit: Kit, picture: Int, at: Vec2, width: Float, time: Float, from: Float, to: Float, grey: Float) {
        val height = width * RATIO
        val view = IntArray(4).also { GLES30.glGetIntegerv(GLES30.GL_VIEWPORT, it, 0) }
        val unit = view[3].toFloat()
        GLES30.glEnable(GLES30.GL_SCISSOR_TEST)
        GLES30.glScissor(
            (from * unit).toInt(), ((1f - at.y - height / 2) * unit).toInt(),
            ((to - from) * unit).toInt().coerceAtLeast(0), (height * unit).toInt(),
        )
        kit.painter.grey = grey
        kit.toon.grey = grey
        scene(kit, picture, at, width / 8f, time)
        kit.painter.flush()
        kit.painter.grey = 0f
        kit.toon.grey = 0f
        GLES30.glDisable(GLES30.GL_SCISSOR_TEST)
    }

    /** [u] is an eighth of the width, so a picture reaches from -4 to 4 and from -2.5 to 2.5. */
    private fun scene(kit: Kit, picture: Int, at: Vec2, u: Float, t: Float) {
        val p = kit.painter
        fun spot(x: Float, y: Float) = at + Vec2(x * u, y * u)
        fun sky(tint: Int) = p.rect(at.x - 4 * u, at.y - 2.5f * u, 8 * u, 5 * u, tint)
        fun city(y: Float) = repeat(8) { i ->
            val tall = 1.3f + 0.9f * abs(sin(i * 2.1f))
            val x = -4f + i
            p.rect(at.x + x * u, at.y + (y - tall) * u, 0.94f * u, (tall + 3) * u, Tokens.INK)
            p.rect(at.x + (x + 0.07f) * u, at.y + (y - tall + 0.07f) * u, 0.80f * u, (tall + 3) * u, Tokens.PAINT[i % 6])
            for (w in 0..1) p.rect(at.x + (x + 0.2f + w * 0.32f) * u, at.y + (y - tall + 0.3f) * u, 0.2f * u, 0.25f * u, Tokens.PAPER)
        }
        fun blot(x: Float, y: Float, r: Float, sad: Boolean = false) {
            repeat(9) { i ->
                val a = i * 0.698f + t * 0.5f
                p.disc(spot(x + cos(a) * r * 0.75f, y + sin(a) * r * 0.75f), r * 0.36f * u, Tokens.INK)
            }
            p.disc(spot(x, y), r * 0.9f * u, Tokens.INK)
            for (e in listOf(-0.34f, 0.34f)) {
                p.disc(spot(x + e * r, y - 0.15f * r), r * 0.28f * u, Tokens.PAPER)
                p.disc(spot(x + e * r, y - (if (sad) 0.02f else 0.18f) * r), r * 0.13f * u, Tokens.INK)
            }
            val mouth = List(7) { i -> (i / 3f - 1).let { m -> spot(x + m * 0.35f * r, y + (0.45f + (if (sad) 0.15f else -0.15f) * m * m) * r) } }
            for (i in 0..5) p.stick(mouth[i], mouth[i + 1], 0.09f * r * u, Tokens.PAPER)
        }
        fun hero(hero: Hero, x: Float, y: Float, tall: Float, lift: Float) =
            figure.draw(kit, hero, pose(lift + 0.2f * sin(t * 3 + x)), spot(x, y), tall * u)
        fun splat(x: Float, y: Float, r: Float, tint: Int) {
            p.disc(spot(x, y), r * 0.6f * u, tint)
            repeat(8) { i ->
                val a = i * 0.785f + x
                val far = r * (0.75f + 0.35f * abs(sin(i * 2.3f + y)))
                p.line(spot(x, y), spot(x + cos(a) * far, y + sin(a) * far), 0.35f * r * u, tint, 0.1f * r * u)
                p.disc(spot(x + cos(a) * far, y + sin(a) * far), 0.12f * r * u, tint)
            }
        }
        fun say(y: Float, size: Float = 0.75f) {
            val text = words[picture]
            val wide = (text.length * 0.25f + 0.8f) * size / 0.75f
            p.disc(spot(-wide / 2 + 0.2f, y), size * 0.62f * u, Tokens.INK)
            p.disc(spot(wide / 2 - 0.2f, y), size * 0.62f * u, Tokens.INK)
            p.rect(at.x - (wide / 2 - 0.2f) * u, at.y + (y - size * 0.62f) * u, (wide - 0.4f) * u, size * 1.24f * u, Tokens.INK)
            kit.say(text, spot(0f, y), size * 0.95f * u)
        }
        when (picture) {
            0 -> {
                sky(Tokens.PAINT[4]); p.burst(spot(2.7f, -1.5f), 0.9f * u, Tokens.PAINT[2], 14, t * 0.3f); city(0.9f); say(1.9f)
            }
            1 -> {
                sky(Tokens.PAINT[1]); city(1.2f); blot(0f, -0.4f, 1.5f)
                repeat(6) { i -> p.disc(spot(-3f + i * 1.2f, 1.2f - (t * 0.6f + i * 0.37f) % 1.4f), 0.13f * u, Tokens.PAINT[i]) }
                say(1.9f)
            }
            2 -> {
                sky(Tokens.QUIET); city(0.8f); blot(2.4f, 1.3f, 0.6f); say(-1.8f)
            }
            3 -> {
                sky(Tokens.PAINT[2]); p.burst(at, 3.6f * u, Tokens.PAINT[1], 16, t * 0.2f)
                Hero.entries.forEachIndexed { i, h -> hero(h, -2.7f + i * 1.8f, 0.2f, 2.2f, 0.9f) }
                say(2.0f)
            }
            4 -> {
                sky(Tokens.PAINT[3]); splat(1.4f, -0.7f, 1.2f, 0xFFFF74B8.toInt()); splat(2.7f, 0.6f, 0.9f, Tokens.PAINT[2]); splat(0.6f, 0.9f, 0.7f, Tokens.PAINT[1])
                hero(Hero.LION, -2.2f, 0.1f, 2.9f, 0.6f); say(2.0f)
            }
            5 -> {
                sky(Tokens.PAINT[5])
                for ((x, y, tint) in listOf(Triple(-1.1f, -0.9f, Tokens.LEFT), Triple(3.1f, -0.9f, Tokens.RIGHT), Triple(-1.1f, 0.8f, Tokens.PAINT[2]))) {
                    val r = 0.65f + 0.12f * abs(sin(t * 4 + x))
                    p.disc(spot(x, y), (r + 0.08f) * u, Tokens.INK); p.disc(spot(x, y), r * u, tint); p.disc(spot(x, y), r * 0.55f * u, Tokens.PAPER)
                }
                hero(Hero.ROBOT, 1.0f, 0.0f, 2.7f, 0.5f); hero(Hero.OWL, -2.9f, 0.2f, 2.2f, 0.8f); say(2.0f)
            }
            6 -> {
                sky(Tokens.PAINT[4]); for (i in 0..5) splat(-2.8f + i * 1.15f, -1.2f + 1.1f * (i % 3), 0.95f, Tokens.PAINT[i])
                blot(2.4f, -0.2f, 1.1f, sad = true); hero(Hero.TRICERATOPS, -1.8f, 0.2f, 2.8f, 1.0f); say(2.0f)
            }
            else -> {
                sky(Tokens.PAINT[2]); city(1.4f); p.burst(spot(0f, -1.5f), 0.8f * u, Tokens.PAPER, 14, t * 0.3f)
                Hero.entries.forEachIndexed { i, h -> hero(h, listOf(-3.1f, -1.6f, 1.6f, 3.1f)[i], 0.4f, 1.9f, 0.9f) }
                blot(0f, 0.6f, 0.75f); say(2.05f)
            }
        }
    }

    /** A figure with both arms raised by [lift], -1 down to 1 up. */
    private fun pose(lift: Float): Body {
        val points = MutableList(Joint.COUNT) { Point(Vec2(0f, -0.8f), 1f) }
        fun put(joint: Int, x: Float, y: Float) { points[joint] = Point(Vec2(x, y), 1f) }
        for ((side, joints) in listOf(
            -1f to listOf(Joint.LEFT_EAR, Joint.LEFT_SHOULDER, Joint.LEFT_ELBOW, Joint.LEFT_WRIST, Joint.LEFT_HIP),
            1f to listOf(Joint.RIGHT_EAR, Joint.RIGHT_SHOULDER, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST, Joint.RIGHT_HIP),
        )) {
            val a = lift * PI.toFloat() / 2
            put(joints[0], side * 0.3f, -0.85f)
            put(joints[1], side * 0.5f, 0f)
            put(joints[2], side * (0.5f + 0.5f * cos(a)), -0.5f * sin(a))
            put(joints[3], side * (0.5f + 0.95f * cos(a * 1.1f)), -0.95f * sin(a * 1.1f))
            put(joints[4], side * 0.35f, 1.45f)
        }
        return Body(points)
    }

    companion object {
        const val RATIO = 5f / 8f
    }
}

/** The whole book, reached from the hub. */
class BookScreen : Menu() {
    private var stars = 0

    override fun enter(hand: Stagehand) {
        stars = hand.progress.stars
        hand.music(com.whoosh.audio.Mood.RESULT)
        super.enter(hand)
    }

    // Home above the head, like every choice; the pages, which are only looked at, sit below it.
    override fun items(hand: Stagehand) = listOf(
        Item(Spots.at(0f, HOME_Y), 0.085f, { h, at -> disc(h, at, 0.085f, Tokens.PAINT[4]); home(h, at, 0.65f) }, Tokens.PAINT[4], HOME_SIGN) { it.go(Hub()) },
    )

    override fun drawExtra(hand: Stagehand, players: List<com.whoosh.game.Player>) {
        val width = 0.385f
        repeat(Book.PICTURES) { i ->
            val at = Vec2(Stage.WIDTH / 2 + (i % 4 - 1.5f) * (width + 0.035f), 0.42f + (i / 4) * 0.28f)
            hand.comic.draw(hand.kit, i, at, width, Book.colour(i, stars), hand.now)
        }
        hand.kit.painter.star(Vec2(Stage.WIDTH / 2 + 0.2f, HOME_Y), 0.05f, Tokens.GOOD)
        hand.kit.say(stars.toString(), Vec2(Stage.WIDTH / 2 + 0.28f, HOME_Y), 0.1f, align = 0f)
    }

    private companion object {
        const val HOME_Y = 0.15f
    }
}
