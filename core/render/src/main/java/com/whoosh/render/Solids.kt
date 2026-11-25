package com.whoosh.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Builds closed solids in code. */
object Solids {
    /**
     * A ball whose surface is pushed around by [shape] and painted by [paint]. Both get the unit
     * direction from the centre; y points up.
     */
    fun ball(
        rings: Int = 18,
        segments: Int = 28,
        shape: (Vec3) -> Vec3 = { it },
        paint: (Vec3) -> Int,
    ): Mesh {
        fun direction(ring: Int, segment: Int): Vec3 {
            // Poles and the seam must be bit-identical or the solid would have hairline gaps.
            val s = segment % segments
            if (ring == 0) return Vec3(0f, 1f, 0f)
            if (ring == rings) return Vec3(0f, -1f, 0f)
            val v = ring * PI / rings
            val u = s * 2 * PI / segments
            return Vec3((sin(v) * cos(u)).toFloat(), cos(v).toFloat(), (sin(v) * sin(u)).toFloat())
        }
        fun normal(d: Vec3): Vec3 {
            val side = (if (d.y * d.y > 0.9f) Vec3(1f, 0f, 0f) else Vec3(0f, 1f, 0f)) cross d
            val u = side.unit() * STEP
            val v = (d cross side.unit()) * STEP
            val a = shape((d + u).unit()) - shape((d - u).unit())
            val b = shape((d + v).unit()) - shape((d - v).unit())
            val n = (a cross b).unit()
            return if ((n dot shape(d)) < 0f) n * -1f else n
        }
        fun vertex(d: Vec3) = Vertex(shape(d), normal(d), paint(d))
        val out = ArrayList<Vertex>()
        for (r in 0 until rings) for (s in 0 until segments) {
            val a = vertex(direction(r, s))
            val b = vertex(direction(r + 1, s))
            val c = vertex(direction(r + 1, s + 1))
            val d = vertex(direction(r, s + 1))
            if (r < rings - 1) out += listOf(a, c, b)
            if (r > 0) out += listOf(a, d, c)
        }
        return Mesh(out)
    }

    private const val STEP = 0.02f
}
