package com.whoosh.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class HeroMeshesTest {
    /** An inside-out part shows only its ink outline. */
    @Test
    fun everyPartFacesOutwards() {
        for (hero in Hero.entries) HeroMeshes.of(hero).forEachIndexed { i, part ->
            assertTrue("$hero part $i is inside out", part.volume > 0)
        }
    }

    @Test
    fun normalsAgreeWithTheTriangles() {
        for (hero in Hero.entries) HeroMeshes.of(hero).forEachIndexed { i, part ->
            val wrong = part.vertices.chunked(3).count { (a, b, c) ->
                val face = (b.at - a.at) cross (c.at - a.at)
                face.length > 1e-6f && (face.unit() dot (a.normal + b.normal + c.normal).unit()) < 0f
            }
            assertTrue("$hero part $i: $wrong", wrong < part.vertices.size / 3 * 0.03)
        }
    }

    @Test
    fun nothingCoversTheFace() {
        for (hero in Hero.entries) for (part in HeroMeshes.of(hero)) {
            assertTrue("$hero", part.vertices.none { it.at.x * it.at.x + it.at.y * it.at.y < 0.8f })
        }
    }
}
