package com.whoosh.render

import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Float) = Vec3(x * k, y * k, z * k)
    infix fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: Vec3) = Vec3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    val length: Float get() = sqrt(this dot this)
    fun unit(): Vec3 = length.let { if (it < 1e-9f) this else this * (1f / it) }
}

/** [colour] is 0xAARRGGBB. */
data class Vertex(val at: Vec3, val normal: Vec3, val colour: Int)

/** A closed solid: every three vertices are a triangle, counter-clockwise seen from outside. */
class Mesh(val vertices: List<Vertex>) {
    init {
        require(vertices.size % 3 == 0)
    }

    val volume: Float
        get() = vertices.chunked(3).sumOf { (a, b, c) ->
            ((a.at cross b.at) dot c.at).toDouble()
        }.toFloat() / 6
}
