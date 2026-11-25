package com.whoosh.fruit

import com.whoosh.render.Flesh
import com.whoosh.render.Mesh
import com.whoosh.render.Solids
import com.whoosh.render.Vec3
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** The shape of a fruit, what is inside it, and the colour its juice paints. */
class Look(val mesh: Mesh, val flesh: Flesh, val juice: Int)

/** Every fruit, modelled in code. A mesh unit is roughly the fruit's radius; y points up. */
object Looks {
    private fun argb(rgb: Int) = 0xFF000000.toInt() or rgb

    private val LEAF = argb(0x4FA63A)
    private val WOOD = argb(0x6B4A2B)

    private fun stem(height: Float) =
        Solids.ball(8, 8, { Vec3(it.x * 0.07f, height + it.y * 0.2f, it.z * 0.07f) }) { WOOD }

    private fun leaf(height: Float) =
        Solids.ball(8, 12, { Vec3(0.27f + it.x * 0.27f, height + it.y * 0.06f + it.x * 0.1f, it.z * 0.13f) }) { LEAF }

    private fun join(vararg meshes: Mesh) = Mesh(meshes.flatMap { it.vertices })

    /** Pulls the poles in, as at the top and bottom of an apple. */
    private fun dimpled(d: Vec3, depth: Float): Vec3 {
        val top = exp(-(1 - abs(d.y)) * 9f)
        return d * (1f - depth * top)
    }

    private fun stripes(d: Vec3): Boolean {
        val a = atan2(d.z, d.x)
        return sin(a * 7f) > 0.15f
    }

    private val apple = Look(
        join(
            Solids.ball(shape = { dimpled(it, 0.30f) }) { if (sin(it.x * 23 + it.z * 17) > 0.96f) argb(0xFF7A5C) else argb(0xE5342E) },
            stem(0.85f), leaf(0.9f),
        ),
        // Juice is never red: a child should see paint, not blood.
        Flesh(argb(0xE5342E), argb(0xFFF3CF), 0.10f), argb(0xA9DB3C),
    )

    private val orange = Look(
        join(Solids.ball(shape = { dimpled(it, 0.06f) }) { argb(0xFF8A1F) }, leaf(0.97f)),
        Flesh(argb(0xFFE3B0), argb(0xFFA63D), 0.16f), argb(0xFF8A1F),
    )

    private val lemon = Look(
        Solids.ball(shape = {
            val tip = exp(-(1 - abs(it.y)) * 14f)
            Vec3(it.x * 0.86f, it.y * (1.12f + 0.22f * tip), it.z * 0.86f)
        }) { argb(0xFFD84A) },
        Flesh(argb(0xFFF6C4), argb(0xFFE66E), 0.15f), argb(0xFFD84A),
    )

    private val kiwi = Look(
        Solids.ball(shape = { Vec3(it.x * 0.88f, it.y * 1.08f, it.z * 0.88f) }) {
            if (sin(it.x * 40) * sin(it.y * 40) > 0.5f) argb(0x9A7444) else argb(0x80592F)
        },
        Flesh(argb(0x80592F), argb(0x7FCB3B), 0.07f), argb(0x5CC23E),
    )

    private val watermelon = Look(
        Solids.ball(18, 56, { Vec3(it.x, it.y * 1.16f, it.z) }) { if (stripes(it)) argb(0x2F8F3A) else argb(0x7CCB52) },
        Flesh(argb(0xDDF2B8), argb(0xF2405A), 0.13f), argb(0xFF74B8),
    )

    private val pomegranate = Look(
        join(
            Solids.ball(shape = { dimpled(it, 0.10f) }) { argb(0xB5243B) },
            Solids.ball(10, 12, {
                val flare = 0.16f + 0.16f * (it.y + 1) / 2 * (0.75f + 0.25f * cos(atan2(it.z, it.x) * 5))
                Vec3(it.x * flare * 1.4f, 1.0f + it.y * 0.18f, it.z * flare * 1.4f)
            }) { argb(0x8E1B2E) },
        ),
        Flesh(argb(0xFFE9C9), argb(0xD81F4E), 0.16f), argb(0xB14FD8),
    )

    private val star = Look(
        // The ball's poles become front and back, so that no seam crosses the points.
        Solids.ball(16, 60, {
            val a = atan2(-it.z, it.x)
            val r = 0.80f + 0.34f * cos((a - 1.5708f) * 5)
            Vec3(it.x * r, -it.z * r, it.y * 0.45f)
        }) { argb(0xFFCF2E) },
        Flesh(argb(0xFFCF2E), argb(0xFFF3A8), 0.12f), argb(0x2CB5E0),
    )

    private val all = mapOf(
        Kind.APPLE to apple, Kind.ORANGE to orange, Kind.LEMON to lemon, Kind.KIWI to kiwi,
        Kind.WATERMELON to watermelon, Kind.POMEGRANATE to pomegranate, Kind.STAR to star,
        Kind.GIANT to watermelon,
    )

    /** Ink is drawn flat, so it has no look. */
    fun of(kind: Kind): Look? = all[kind]

    val fruit: Set<Kind> get() = all.keys
}
