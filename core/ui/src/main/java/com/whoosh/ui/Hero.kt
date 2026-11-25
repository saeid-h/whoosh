package com.whoosh.ui

import com.whoosh.audio.Sfx
import com.whoosh.render.Mesh
import com.whoosh.render.Solids
import com.whoosh.render.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** Names are placeholders until the players choose their own. [skin] and [suit] colour the figure. */
enum class Hero(val skin: Int, val suit: Int, val band: Int, val call: Sfx) {
    LION(0xFFFFB52E.toInt(), 0xFFE5342E.toInt(), 0xFFE5342E.toInt(), Sfx.LION),
    OWL(0xFF9FB4D9.toInt(), 0xFF2C6BE0.toInt(), 0xFFFFCF2E.toInt(), Sfx.OWL),
    ROBOT(0xFFC9D3DC.toInt(), 0xFF17A6A6.toInt(), 0xFF2CE0D0.toInt(), Sfx.ROBOT),
    TRICERATOPS(0xFF7CC552.toInt(), 0xFFFF8A1F.toInt(), 0xFFFF8A1F.toInt(), Sfx.TRICERATOPS),
}

/**
 * What each hero wears on the head, made in code. A mesh unit is the head's radius, y up, z towards the
 * viewer. Nothing lies in front of the face: seeing themselves is what players like.
 */
internal object HeroMeshes {
    /** Parts are separate solids, so that each gets its own ink outline. */
    fun of(hero: Hero): List<Mesh> = when (hero) {
        Hero.LION -> lion()
        Hero.OWL -> owl()
        Hero.ROBOT -> robot()
        Hero.TRICERATOPS -> triceratops()
    }

    /** The smooth inner edge of everything worn round the face. */
    const val INSIDE = 1.12f
    private const val GOLD = 0xFFFFB52E.toInt()
    private const val TAN = 0xFFD98A4A.toInt()

    /** Left and right apart: an outline grows from a solid's middle, which between two would be empty. */
    private fun both(make: (Float) -> Mesh): List<Mesh> = listOf(make(-1f), make(1f))

    private fun blob(x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float, colour: Int) =
        Solids.ball(12, 20, { Vec3(x + it.x * rx, y + it.y * ry, z + it.z * rz) }) { colour }

    /** A horn or tuft from a base towards a direction, [bend] sideways as it goes. */
    private fun spike(base: Vec3, way: Vec3, wide: Float, bend: Vec3, colour: Int, tip: Int = colour): Mesh {
        val up = way.unit()
        val side = (if (abs(up.z) < 0.9f) Vec3(0f, 0f, 1f) else Vec3(1f, 0f, 0f)) cross up
        val u = side.unit()
        val v = u cross up
        return Solids.ball(14, 16, {
            val along = (it.y + 1) / 2
            val taper = wide * (1 - along).pow(0.8f) + 0.02f
            base + way * along + bend * (along * along) + u * (it.x * taper) + v * (it.z * taper)
        }) { if (it.y > 0.2f) tip else colour }
    }

    private fun lion(): List<Mesh> {
        val tufts = 17
        // Pointed, uneven, dark and outward: inward tufts look like teeth, even golden ones like a
        // sunflower.
        fun tuft(a: Float): Float {
            val turns = a * tufts / 6.2832f
            val point = 1 - abs(2 * (turns - floor(turns)) - 1)
            return 0.22f + (0.17f + 0.05f * sin(floor(turns) * 2.7f)) * point - 0.07f * sin(a)
        }
        val mane = Solids.ring(tufts * 8, 10, { INSIDE + tuft(it) }, ::tuft, 0.24f) { _, edge ->
            if (edge > 0.2f) 0xFF8A3A12.toInt() else if (edge > -0.5f) 0xFFB4551B.toInt() else GOLD
        }
        return listOf(mane) +
            both { blob(it * 0.98f, 1.12f, 0.35f, 0.46f, 0.46f, 0.14f, GOLD) } +
            both { blob(it * 0.98f, 1.12f, 0.46f, 0.30f, 0.30f, 0.14f, TAN) }
    }

    private fun owl(): List<Mesh> {
        val feathers = 22
        fun feather(a: Float): Float {
            val turns = a * feathers / 6.2832f
            return 0.17f + 0.11f * abs(sin(turns * 3.1416f))
        }
        val ruff = Solids.ring(feathers * 6, 10, { INSIDE + feather(it) }, ::feather, 0.22f) { a, edge ->
            val row = floor(a * feathers / 6.2832f).toInt()
            if (edge < -0.4f) 0xFFF3EBDD.toInt() else if (row % 2 == 0) 0xFF5E78B0.toInt() else 0xFF7F9BD0.toInt()
        }
        return listOf(ruff) +
            both { spike(Vec3(it * 0.85f, 1.15f, 0.2f), Vec3(it * 0.35f, 0.75f, 0f), 0.26f, Vec3(it * 0.12f, 0f, 0f), 0xFF5E78B0.toInt(), 0xFF3B5288.toInt()) } +
            both { spike(Vec3(it * 0.88f, 1.2f, 0.34f), Vec3(it * 0.25f, 0.48f, 0f), 0.13f, Vec3(it * 0.06f, 0f, 0f), 0xFFF3EBDD.toInt()) }
    }

    private fun robot(): List<Mesh> {
        // A rounded square: the sum of fourth powers instead of squares.
        fun square(a: Float): Float = 1f / (abs(cos(a)).pow(4) + abs(sin(a)).pow(4)).pow(0.25f)
        val helmet = Solids.ring(80, 10, { (INSIDE + 0.17f) * square(it) }, { 0.17f }, 0.30f) { a, edge ->
            val bolt = sin(a * 4).pow(2) > 0.96f
            if (edge < -0.55f) 0xFF2CE0D0.toInt() else if (bolt) 0xFF6E7B86.toInt() else 0xFFC9D3DC.toInt()
        }
        return listOf(
            helmet,
            spike(Vec3(0f, 1.3f, 0f), Vec3(0f, 0.75f, 0f), 0.12f, Vec3(0f, 0f, 0f), 0xFF6E7B86.toInt()),
            blob(0f, 2.1f, 0f, 0.20f, 0.20f, 0.20f, 0xFFFF5A4E.toInt()),
        ) + both { blob(it * 1.55f, 0f, 0.1f, 0.20f, 0.42f, 0.26f, 0xFF17A6A6.toInt()) }
    }

    private fun triceratops(): List<Mesh> {
        val scallops = 12
        // Wide above, narrow under the chin.
        fun frill(a: Float): Float {
            val top = (sin(a) + 1) / 2
            return 0.10f + (0.26f + 0.07f * abs(cos(a * scallops / 2))) * top
        }
        val shield = Solids.ring(96, 10, { INSIDE + frill(it) }, ::frill, 0.20f) { a, edge ->
            val spot = cos(a * scallops) > 0.55f && edge > -0.3f && edge < 0.75f && sin(a) > -0.3f
            if (edge < -0.6f) 0xFF4E9A34.toInt() else if (spot) 0xFFFF8A1F.toInt() else 0xFF7CC552.toInt()
        }
        val bone = 0xFFFFF0CF.toInt()
        return listOf(shield) +
            both { spike(Vec3(it * 0.62f, 1.08f, 0.35f), Vec3(it * 0.30f, 0.95f, 0.25f), 0.22f, Vec3(-it * 0.12f, 0.1f, 0f), bone, 0xFFE8D2A0.toInt()) }
    }
}
