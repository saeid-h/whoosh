package com.whoosh.render

import kotlin.math.roundToInt

/** What the inside of a fruit looks like. */
data class Flesh(val rind: Int, val inside: Int, val rindWidth: Float = 0.12f)

/**
 * Cuts a solid with a plane into two solids. The cut faces are filled with flesh inside a ring of
 * rind. Cut faces must be roughly round, which holds for fruit and for pieces of fruit.
 */
object MeshSlicer {
    /** The part on the side of [normal] first. A part is null when the plane misses the solid. */
    fun cut(mesh: Mesh, normal: Vec3, distance: Float, flesh: Flesh): Pair<Mesh?, Mesh?> {
        val n = normal.unit()
        val front = ArrayList<Vertex>()
        val back = ArrayList<Vertex>()
        val rim = ArrayList<Pair<Vec3, Vec3>>()
        for (i in mesh.vertices.indices step 3) {
            split(mesh.vertices, i, n, distance, front, back, rim)
        }
        if (front.isEmpty() || back.isEmpty()) {
            return (if (front.isEmpty()) null else mesh) to (if (back.isEmpty()) null else mesh)
        }
        for (loop in loops(rim)) cap(loop, n, flesh, front, back)
        return Mesh(front) to Mesh(back)
    }

    private fun split(
        v: List<Vertex>,
        first: Int,
        n: Vec3,
        distance: Float,
        front: MutableList<Vertex>,
        back: MutableList<Vertex>,
        rim: MutableList<Pair<Vec3, Vec3>>,
    ) {
        val triangle = List(3) { v[first + it] }
        // A vertex exactly on the plane counts as in front, so each triangle has a clear answer.
        val height = triangle.map { (it.at dot n) - distance }
        val above = height.map { it >= 0f }
        if (above.all { it }) {
            front += triangle
            return
        }
        if (above.none { it }) {
            back += triangle
            return
        }
        // Turn the triangle until the vertex that is alone on its side comes first.
        val alone = above.indices.first { i -> above.count { it == above[i] } == 1 }
        val (a, b, c) = List(3) { triangle[(alone + it) % 3] }
        val (ha, hb, hc) = List(3) { height[(alone + it) % 3] }
        val ab = between(a, b, ha / (ha - hb))
        val ac = between(a, c, ha / (ha - hc))
        val (lone, pair) = if (ha >= 0f) front to back else back to front
        lone += listOf(a, ab, ac)
        pair += listOf(ab, b, c, ab, c, ac)
        // Directed so that the rim runs counter-clockwise seen against the plane's normal.
        rim += if (ha >= 0f) ab.at to ac.at else ac.at to ab.at
    }

    private fun between(a: Vertex, b: Vertex, t: Float) = Vertex(
        a.at + (b.at - a.at) * t,
        (a.normal + (b.normal - a.normal) * t).unit(),
        if (t < 0.5f) a.colour else b.colour,
    )

    private fun loops(rim: List<Pair<Vec3, Vec3>>): List<List<Vec3>> {
        val next = HashMap<Triple<Int, Int, Int>, MutableList<Vec3>>()
        for ((from, to) in rim) if (key(from) != key(to)) {
            next.getOrPut(key(from)) { mutableListOf() } += to
        }
        val found = mutableListOf<List<Vec3>>()
        while (next.isNotEmpty()) {
            val start = next.keys.first()
            val loop = mutableListOf<Vec3>()
            var at = start
            while (true) {
                val ways = next[at] ?: break
                val to = ways.removeAt(ways.lastIndex)
                if (ways.isEmpty()) next.remove(at)
                loop += to
                at = key(to)
                if (at == start) break
            }
            if (loop.size >= 3) found += loop
        }
        return found
    }

    private fun key(p: Vec3) =
        Triple((p.x * GRID).roundToInt(), (p.y * GRID).roundToInt(), (p.z * GRID).roundToInt())

    private fun cap(
        loop: List<Vec3>,
        n: Vec3,
        flesh: Flesh,
        front: MutableList<Vertex>,
        back: MutableList<Vertex>,
    ) {
        val middle = loop.reduce(Vec3::plus) * (1f / loop.size)
        fun face(a: Vec3, b: Vec3, c: Vec3, colour: Int) {
            val down = n * -1f
            front += listOf(a, b, c).map { Vertex(it, down, colour) }
            back += listOf(a, c, b).map { Vertex(it, n, colour) }
        }
        loop.indices.forEach { i ->
            val a = loop[i]
            val b = loop[(i + 1) % loop.size]
            val ai = a + (middle - a) * flesh.rindWidth
            val bi = b + (middle - b) * flesh.rindWidth
            face(b, a, ai, flesh.rind)
            face(b, ai, bi, flesh.rind)
            face(bi, ai, middle, flesh.inside)
        }
    }

    private const val GRID = 20_000f
}
