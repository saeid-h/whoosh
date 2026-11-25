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
            // Outward as long as the shape does not mirror; a solid need not surround the origin.
            return (a cross b).unit()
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

    /**
     * A ring facing the viewer (+z). [thick] gives its half thickness at an angle, [out] how far from
     * the centre its core runs.
     */
    fun ring(
        around: Int = 72,
        across: Int = 10,
        out: (Float) -> Float,
        thick: (Float) -> Float,
        depth: Float,
        paint: (angle: Float, edge: Float) -> Int,
    ): Mesh {
        fun at(i: Int, j: Int): Vec3 {
            val a = ((i % around) * 2 * PI / around).toFloat()
            val b = ((j % across) * 2 * PI / across).toFloat()
            val r = out(a) + thick(a) * cos(b)
            return Vec3(r * cos(a), r * sin(a), depth * sin(b))
        }
        fun vertex(i: Int, j: Int): Vertex {
            val a = ((i % around) * 2 * PI / around).toFloat()
            val b = ((j % across) * 2 * PI / across).toFloat()
            val normal = Vec3(cos(a) * cos(b), sin(a) * cos(b), sin(b) * 1.4f).unit()
            return Vertex(at(i, j), normal, paint(a, cos(b)))
        }
        val mesh = ArrayList<Vertex>()
        for (i in 0 until around) for (j in 0 until across) {
            val a = vertex(i, j)
            val b = vertex(i + 1, j)
            val c = vertex(i + 1, j + 1)
            val d = vertex(i, j + 1)
            mesh += listOf(a, b, c, a, c, d)
        }
        return Mesh(mesh)
    }

    private const val STEP = 0.02f
}
