package com.whoosh.ui

import com.whoosh.game.Player
import com.whoosh.game.Vec2
import com.whoosh.render.Mesh
import com.whoosh.render.Packed
import com.whoosh.render.Solid
import com.whoosh.render.Solids
import com.whoosh.render.Turn
import com.whoosh.render.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** The lion hero: a mane and ears around an open face, an eye band and a paw badge. */
class LionGear {
    private val parts = listOf(
        maneMesh(), earsMesh(0.46f, 0.35f, GOLD), earsMesh(0.30f, 0.46f, TAN),
    ).map { Solid(Packed(it)) }

    fun draw(kit: Kit, players: List<Player>) {
        for (player in players) drawBadge(kit, player)
        val heads = players.mapNotNull { p -> HeadPose.of(p.body)?.let { p to it } }
        kit.painter.flush()
        kit.toon.begin()
        for ((_, head) in heads) for (part in parts) {
            kit.toon.draw(part, head.at, head.radius, turn(head), line = head.radius * 0.07f)
        }
        kit.toon.end()
        for ((player, head) in heads) drawBand(kit, head, if (player.slot == 0) Tokens.P1 else Tokens.P2)
    }

    fun release() = parts.forEach { it.release() }

    /** Stage y runs down and mesh y up, so roll and nod turn the other way. */
    private fun turn(head: HeadPose) =
        Turn.about(Vec3(0f, 0f, 1f), -head.roll) *
            Turn.about(Vec3(0f, 1f, 0f), head.yaw) *
            Turn.about(Vec3(1f, 0f, 0f), head.pitch)

    /** A hero's eye band, drawn flat so that the eyes stay free. */
    private fun drawBand(kit: Kit, head: HeadPose, colour: Int) {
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

    private fun drawBadge(kit: Kit, player: Player) {
        val body = player.body
        val size = body.scale * 0.20f
        val at = body.shoulders + (body.hips - body.shoulders) * 0.28f
        val p = kit.painter
        p.disc(at, size * 1.15f, Tokens.INK)
        p.disc(at, size, Tokens.GOOD)
        p.disc(at + Vec2(0f, size * 0.22f), size * 0.38f, Tokens.INK)
        for (x in listOf(-0.5f, -0.17f, 0.17f, 0.5f)) {
            p.disc(at + Vec2(size * x, -size * (0.45f - abs(x) * 0.45f)), size * 0.16f, Tokens.INK)
        }
    }

    private companion object {
        const val EYE = 14
        val GOLD = 0xFFFFB52E.toInt()
        const val INSIDE = 1.12f
        val TAN = 0xFFD98A4A.toInt()
        val MANE = 0xFFB4551B.toInt()
        val DARK = 0xFF8A3A12.toInt()
        const val TUFTS = 17

        fun maneMesh(): Mesh {
            // The inside stays a smooth circle and tufts point outward: inward ones look like teeth.
            // Pointed, uneven tufts and a dark colour: round, even, golden ones look like a sunflower.
            fun tuft(a: Float): Float {
                val turns = a * TUFTS / 6.2832f
                val point = 1 - abs(2 * (turns - floor(turns)) - 1)
                return 0.22f + (0.17f + 0.05f * sin(floor(turns) * 2.7f)) * point - 0.07f * sin(a)
            }
            return Solids.ring(
                around = TUFTS * 8,
                out = { a -> INSIDE + tuft(a) },
                thick = ::tuft,
                depth = 0.24f,
                paint = { _, edge -> if (edge > 0.2f) DARK else if (edge > -0.5f) MANE else GOLD },
            )
        }

        /** Apart from the mane, so that each gets its own ink outline. */
        fun earsMesh(size: Float, z: Float, colour: Int): Mesh = Mesh(
            listOf(-1f, 1f).flatMap { side ->
                Solids.ball(12, 20, {
                    Vec3(side * 0.98f + it.x * size, 1.12f + it.y * size, z + it.z * 0.14f)
                }) { colour }.vertices
            }
        )
    }
}
