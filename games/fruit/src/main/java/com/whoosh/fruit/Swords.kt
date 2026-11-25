package com.whoosh.fruit

import com.whoosh.game.Vec2
import com.whoosh.render.Painter
import com.whoosh.ui.Hero
import com.whoosh.ui.Tokens
import kotlin.math.PI
import kotlin.math.sin

/**
 * The heroes' toy swords: short, thick and round, nothing like a real one. [wide] is its
 * thickness; [paint] is the juice of the last fruit, wet on the tip.
 */
internal fun Painter.sword(hero: Hero, from: Vec2, tip: Vec2, wide: Float, paint: Int, time: Float) {
    val way = tip - from
    if (way.length < wide * 0.6f) return
    val across = Vec2(-way.y, way.x) * (wide / way.length)

    /** [along] 0 is the hand and 1 the tip; [out] is in widths of the sword. */
    fun at(along: Float, out: Float) = from + way * along + across * out

    fun shape(edge: List<Vec2>, fill: Int) {
        for (i in edge.indices) stick(edge[i], edge[(i + 1) % edge.size], wide * EDGE, Tokens.INK)
        val middle = edge.reduce { a, b -> a + b } * (1f / edge.size)
        for (i in edge.indices) triangle(middle, edge[i], edge[(i + 1) % edge.size], fill)
    }

    /** Both sides of a shape that is [half] wide at each point along it. */
    fun tube(steps: Int, bend: (Float) -> Float = { 0f }, half: (Float) -> Float): List<Vec2> {
        val along = List(steps + 1) { it.toFloat() / steps }
        return along.map { at(it, bend(it) + half(it)) } + along.reversed().map { at(it, bend(it) - half(it)) }
    }

    fun guard(colour: Int, half: Float) {
        for ((grow, tint) in listOf(0.36f to Tokens.INK, 0.20f to colour)) stick(at(0.21f, -half), at(0.21f, half), wide * grow, tint)
    }

    when (hero) {
        Hero.LION -> {
            shape(tube(14) { t -> if (t < 0.6f) 0.34f + 0.16f * t else 0.436f * roundEnd((t - 0.6f) / 0.4f) }, GOLD)
            line(at(0.2f, -0.17f), at(0.84f, -0.14f), wide * 0.22f, GOLD_DARK, wide * 0.08f)
            line(at(0.32f, 0.17f), at(0.66f, 0.17f), wide * 0.10f, Tokens.PAPER, wide * 0.05f)
            guard(MANE, 0.85f)
            // A mane round the handle.
            for (i in -2..2) {
                val foot = at(0.20f, i * 0.40f)
                val out = at(0.04f + 0.02f * i * i, i * 0.60f)
                line(foot, out, wide * 0.50f, Tokens.INK, wide * 0.10f)
                line(foot, out, wide * 0.34f, MANE, 0f)
            }
        }
        Hero.OWL -> {
            fun leaf(t: Float) = 0.12f + 0.46f * sin(PI.toFloat() * t.coerceIn(0.02f, 1f)) * (0.6f + 0.4f * t)
            shape(tube(12, half = ::leaf), hero.skin)
            // Barbs, then the quill.
            for (i in 2..8) for (side in listOf(-1f, 1f)) {
                val t = i / 10f
                line(at(t, 0f), at(t + 0.07f, side * leaf(t) * 0.8f), wide * 0.08f, FEATHER, wide * 0.03f)
            }
            line(at(0f, 0f), at(0.97f, 0f), wide * 0.14f, Tokens.PAPER, wide * 0.05f)
        }
        Hero.ROBOT -> {
            val glow = 0.46f + 0.04f * sin(time * 6f)
            for (i in 0 until PIXELS) {
                val a = (i + 0.06f) / PIXELS
                val b = (i + 0.94f) / PIXELS
                val half = if (i == PIXELS - 1) glow * 0.7f else glow
                shape(listOf(at(a, -half), at(b, -half), at(b, half), at(a, half)), if (i % 2 == 0) hero.band else hero.suit)
                line(at(a + 0.03f, half * 0.45f), at(b - 0.03f, half * 0.45f), wide * 0.12f, Tokens.PAPER)
            }
            guard(STEEL, 0.75f)
        }
        Hero.TRICERATOPS -> {
            fun bend(t: Float) = 0.5f * t * t - 0.1f
            shape(tube(12, ::bend) { t -> 0.50f * (1f - t) + 0.10f }, BONE)
            line(at(0.1f, bend(0.1f) - 0.22f), at(0.85f, bend(0.85f) - 0.06f), wide * 0.26f, BONE_DARK, wide * 0.05f)
            for (t in listOf(0.2f, 0.42f, 0.62f)) {
                val half = 0.5f * (1f - t) + 0.06f
                line(at(t, bend(t) - half), at(t + 0.03f, bend(t) + half), wide * 0.09f, BONE_RING)
            }
        }
    }
    val end = if (hero == Hero.TRICERATOPS) at(0.97f, 0.38f) else at(0.95f, 0f)
    disc(end, wide * 0.34f, Tokens.INK)
    disc(end, wide * 0.25f, paint)
    disc(end + Vec2(-0.08f, -0.08f) * wide, wide * 0.07f, Tokens.PAPER)
}

private fun roundEnd(t: Float) = kotlin.math.sqrt((1f - t * t).coerceAtLeast(0.01f))

private const val EDGE = 0.16f
private const val PIXELS = 5
private const val GOLD = 0xFFFFC93C.toInt()
private const val GOLD_DARK = 0xFFE59A1F.toInt()
private const val STEEL = 0xFF6E7B86.toInt()
private const val MANE = 0xFFB4551B.toInt()
private const val FEATHER = 0xFF5E78B0.toInt()
private const val BONE = 0xFFFFF0CF.toInt()
private const val BONE_DARK = 0xFFE8D2A0.toInt()
private const val BONE_RING = 0xFFCBAF78.toInt()
