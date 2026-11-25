package com.whoosh.render

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshSlicerTest {
    private val ball = Solids.ball(paint = { -1 })
    private val banana = Solids.ball(
        shape = { Vec3(it.x * 1.6f, it.y * 0.4f + it.x * it.x * 0.5f, it.z * 0.4f) }, paint = { -1 },
    )
    private val flesh = Flesh(rind = 1, inside = 2)

    private fun openEdges(mesh: Mesh): Int {
        fun key(p: Vec3) = Triple((p.x * 5000).roundToInt(), (p.y * 5000).roundToInt(), (p.z * 5000).roundToInt())
        val edges = HashMap<Any, Int>()
        for ((a, b, c) in mesh.vertices.map { key(it.at) }.chunked(3)) {
            for ((from, to) in listOf(a to b, b to c, c to a)) if (from != to) {
                // Each edge must be walked once in each direction.
                edges.merge(from to to, 1, Int::plus)
                edges.merge(to to from, -1, Int::plus)
            }
        }
        return edges.values.count { it != 0 }
    }

    @Test
    fun aBallIsClosedAndHasAboutTheRightVolume() {
        assertEquals(0, openEdges(ball))
        assertEquals(4.0 / 3 * PI, ball.volume.toDouble(), 0.15)
    }

    @Test
    fun aRingIsClosedAndFacesOutwards() {
        val ring = Solids.ring(out = { 1f }, thick = { 0.2f }, depth = 0.2f, paint = { _, _ -> -1 })
        assertEquals(0, openEdges(ring))
        assertEquals(2 * PI * PI * 0.04, ring.volume.toDouble(), 0.06)
    }

    @Test
    fun halvesAreClosedAndLoseNothing() {
        val random = Random(7)
        for (solid in listOf(ball, banana)) repeat(40) {
            val n = Vec3(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f, random.nextFloat() - 0.5f).unit()
            val middle = if (solid === banana) Vec3(0f, 0.2f, 0f) else Vec3(0f, 0f, 0f)
            val (front, back) = MeshSlicer.cut(solid, n, (n dot middle) + random.nextFloat() * 0.4f - 0.2f, flesh)
            assertNotNull(front)
            assertNotNull(back)
            assertEquals(solid.volume, front!!.volume + back!!.volume, solid.volume * 0.005f)
            assertTrue(front.volume > 0 && back.volume > 0)
            assertEquals(0, openEdges(front))
            assertEquals(0, openEdges(back))
        }
    }

    @Test
    fun aPieceCanBeCutAgain() {
        val half = MeshSlicer.cut(ball, Vec3(0f, 1f, 0f), 0.05f, flesh).first!!
        val (a, b) = MeshSlicer.cut(half, Vec3(1f, 0.2f, 0f), 0.1f, flesh)
        assertEquals(half.volume, a!!.volume + b!!.volume, half.volume * 0.005f)
        assertEquals(0, openEdges(a))
    }

    @Test
    fun theCutFaceIsFleshInsideRind() {
        val half = MeshSlicer.cut(ball, Vec3(0f, 1f, 0f), 0.01f, flesh).first!!
        val inside = half.vertices.filter { it.colour == 2 }
        assertTrue(inside.isNotEmpty() && half.vertices.any { it.colour == 1 })
        assertTrue(inside.all { abs(it.at.y - 0.01f) < 1e-3 && it.normal.y < -0.99f })
    }

    @Test
    fun aPlaneThatMissesCutsNothing() {
        val (front, back) = MeshSlicer.cut(ball, Vec3(0f, 1f, 0f), 3f, flesh)
        assertNull(front)
        assertTrue(back === ball)
    }
}
