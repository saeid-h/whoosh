package com.whoosh.ui

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Vec2
import com.whoosh.render.Packed
import com.whoosh.render.Solid
import com.whoosh.render.Solids
import com.whoosh.render.Turn
import kotlin.math.ceil

/** A toy hero made of balls that does what a body does. */
class HeroFigure(private val gear: HeroGear) {
    private class Skin(val head: Solid, val suit: Solid)

    private val skins = HashMap<Hero, Skin>()

    /**
     * [height] is from the hips to the top of the head, roughly. [sway] moves the upper body over feet that
     * stay, in shoulder widths.
     */
    fun draw(kit: Kit, hero: Hero, body: Body, at: Vec2, height: Float, sway: Vec2 = Vec2(0f, 0f)) {
        val skin = skins.getOrPut(hero) {
            fun ball(colour: Int) = Solid(Packed(Solids.ball(12, 18) { colour }))
            Skin(ball(hero.skin), ball(hero.suit))
        }
        val size = height / 2.6f
        val centre = body.shoulders
        val neck = at + sway * size
        fun place(joint: Int) = neck + (body[joint].at - centre) * (size / body.scale)
        kit.painter.flush()
        kit.toon.begin()
        fun limb(a: Vec2, b: Vec2, thick: Float, solid: Solid) {
            val steps = ceil((b - a).length / (thick * 0.4f)).toInt().coerceIn(1, 16)
            for (i in 0..steps) {
                kit.toon.draw(solid, a + (b - a) * (i / steps.toFloat()), thick, Turn.NONE, line = size * 0.035f)
            }
        }
        val hips = at + sway * (size * 0.6f) + Vec2(0f, size * 1.35f)
        limb(neck + Vec2(0f, size * 0.25f), hips, size * 0.44f, skin.suit)
        // Legs are often out of the picture, so a toy's short ones always stand.
        for (x in listOf(-0.24f, 0.24f)) {
            limb(hips + Vec2(size * x, 0f), at + Vec2(size * x * 1.3f, size * 1.9f), size * 0.18f, skin.suit)
        }
        val real = HeadPose.of(body)
        val head = HeadPose(
            neck - Vec2(0f, size * 0.62f), size * 0.55f, real?.roll ?: 0f, real?.yaw ?: 0f, real?.pitch ?: 0f,
        )
        kit.toon.draw(skin.head, head.at, head.radius, Turn.NONE, line = size * 0.035f)
        gear.drawHead(kit, hero, head)
        kit.toon.end()
        gear.drawBand(kit, head, hero.band)
        face(kit, head)
        // Last and in front: a hand hidden behind the body cannot be copied.
        kit.painter.flush()
        kit.toon.begin()
        for ((s, e, w) in ARMS) {
            limb(place(s), place(e), size * 0.15f, skin.suit)
            limb(place(e), place(w), size * 0.13f, skin.head)
            kit.toon.draw(skin.head, place(w), size * 0.21f, Turn.NONE, line = size * 0.035f)
        }
        kit.toon.end()
    }

    private fun face(kit: Kit, head: HeadPose) {
        val r = head.radius
        val shift = head.yaw * 0.5f
        for (x in listOf(-0.40f, 0.40f)) {
            kit.painter.disc(head.at + Vec2(r * (x + shift), -r * 0.10f), r * 0.16f, Tokens.PAPER)
            kit.painter.disc(head.at + Vec2(r * (x + shift * 1.3f), -r * 0.08f), r * 0.09f, Tokens.INK)
        }
        val mouth = List(7) { i ->
            val t = i / 3f - 1
            head.at + Vec2(r * (0.34f * t + shift), r * (0.52f - 0.16f * t * t))
        }
        for (i in 0 until mouth.size - 1) kit.painter.stick(mouth[i], mouth[i + 1], r * 0.09f, Tokens.INK)
    }

    fun release() {
        skins.values.forEach { it.head.release(); it.suit.release() }
        skins.clear()
    }

    private companion object {
        val ARMS = listOf(
            Triple(Joint.LEFT_SHOULDER, Joint.LEFT_ELBOW, Joint.LEFT_WRIST),
            Triple(Joint.RIGHT_SHOULDER, Joint.RIGHT_ELBOW, Joint.RIGHT_WRIST),
        )
    }
}
