package com.whoosh.ui

import com.whoosh.game.Player
import com.whoosh.game.Vec2
import com.whoosh.render.Packed
import com.whoosh.render.Solid
import com.whoosh.render.Turn
import com.whoosh.render.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Draws what the players' heroes wear onto the players. */
class HeroGear {
    // Made on first use: solids need the drawing thread.
    private val solids = HashMap<Hero, List<Solid>>()

    fun draw(kit: Kit, players: List<Player>, hero: (Int) -> Hero) {
        for (player in players) drawBadge(kit, player, hero(player.slot))
        val heads = players.mapNotNull { p -> HeadPose.of(p.body)?.let { p to it } }
        kit.painter.flush()
        kit.toon.begin()
        for ((player, head) in heads) drawHead(kit, hero(player.slot), head)
        kit.toon.end()
        for ((player, head) in heads) drawBand(kit, head, hero(player.slot).band)
    }

    /** Between `toon.begin` and `toon.end`. */
    internal fun drawHead(kit: Kit, hero: Hero, head: HeadPose) {
        val parts = solids.getOrPut(hero) { HeroMeshes.of(hero).map { Solid(Packed(it)) } }
        for (part in parts) kit.toon.draw(part, head.at, head.radius, turn(head), line = head.radius * 0.07f)
    }

    fun release() {
        solids.values.flatten().forEach { it.release() }
        solids.clear()
    }

    /** Stage y runs down and mesh y up, so roll and nod turn the other way. */
    private fun turn(head: HeadPose) =
        Turn.about(Vec3(0f, 0f, 1f), -head.roll) *
            Turn.about(Vec3(0f, 1f, 0f), head.yaw) *
            Turn.about(Vec3(1f, 0f, 0f), head.pitch)

    /** A hero's eye band, drawn flat so that the eyes stay free. */
    internal fun drawBand(kit: Kit, head: HeadPose, colour: Int) {
        val r = head.radius
        val right = Vec2(cos(head.roll), sin(head.roll))
        val down = Vec2(-right.y, right.x)
        val shift = sin(head.yaw) * 0.55f
        val middle = head.at + right * (r * shift) + down * (r * (-0.10f + sin(head.pitch) * 0.4f))
        val squeeze = cos(head.yaw)
        fun at(x: Float, y: Float) = middle + right * (r * x * squeeze) + down * (r * y)
        // A frame of sticks around each eye instead of a filled shape with holes.
        for ((width, tint) in listOf(0.30f to Tokens.INK, 0.20f to colour)) {
            for (side in listOf(-1f, 1f)) {
                val ring = List(EYE) { i ->
                    val a = i * 6.2832f / EYE
                    at(side * 0.40f + cos(a) * 0.30f, sin(a) * 0.22f)
                }
                for (i in ring.indices) kit.painter.stick(ring[i], ring[(i + 1) % EYE], r * width, tint)
                kit.painter.line(at(side * 0.62f, -0.06f), at(side * 1.02f, -0.30f), r * width * 1.3f, tint, r * width * 0.3f)
            }
        }
    }

    private fun drawBadge(kit: Kit, player: Player, hero: Hero) {
        val body = player.body
        val at = body.shoulders + (body.hips - body.shoulders) * 0.28f
        badge(kit, at, body.scale * 0.20f, hero)
    }

    private companion object {
        const val EYE = 14
    }
}

/** A hero's sign, also used where a picture of the hero is too much. */
fun badge(kit: Kit, at: Vec2, size: Float, hero: Hero) {
    val p = kit.painter
    p.disc(at, size * 1.15f, Tokens.INK)
    p.disc(at, size, Tokens.GOOD)
    when (hero) {
        Hero.LION -> {
            p.disc(at + Vec2(0f, size * 0.22f), size * 0.38f, Tokens.INK)
            for (x in listOf(-0.5f, -0.17f, 0.17f, 0.5f)) {
                p.disc(at + Vec2(size * x, -size * (0.45f - abs(x) * 0.45f)), size * 0.16f, Tokens.INK)
            }
        }
        Hero.OWL -> for (x in listOf(-0.36f, 0.36f)) {
            p.disc(at + Vec2(size * x, 0f), size * 0.36f, Tokens.INK)
            p.disc(at + Vec2(size * x, 0f), size * 0.22f, Tokens.PAPER)
            p.disc(at + Vec2(size * x, 0f), size * 0.11f, Tokens.INK)
        }
        Hero.ROBOT -> {
            val edge = List(8) { i -> at + Vec2(cos(i * 0.785f), sin(i * 0.785f)) * (size * 0.62f) }
            for (i in edge.indices step 2) p.stick(edge[i], at * 2f - edge[i], size * 0.26f, Tokens.INK)
            for (i in edge.indices) p.disc(edge[i], size * 0.16f, Tokens.INK)
            p.disc(at, size * 0.24f, Tokens.GOOD)
        }
        Hero.TRICERATOPS -> for (x in listOf(-0.5f, 0f, 0.5f)) {
            val tall = if (x == 0f) 0.5f else 0.75f
            val foot = at + Vec2(size * x, size * 0.45f)
            p.triangle(foot - Vec2(size * 0.22f, 0f), foot + Vec2(size * 0.22f, 0f), foot - Vec2(-size * x * 0.2f, size * (tall + 0.4f)), Tokens.INK)
        }
    }
}
