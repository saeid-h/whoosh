package com.whoosh.render

import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Test

class TurnTest {
    private fun same(a: Vec3, b: Vec3) {
        assertEquals(a.x, b.x, 1e-5f)
        assertEquals(a.y, b.y, 1e-5f)
        assertEquals(a.z, b.z, 1e-5f)
    }

    private val quarter = (PI / 2).toFloat()

    @Test
    fun aQuarterTurnAboutZTakesXToY() = same(Vec3(0f, 1f, 0f), Turn.about(Vec3(0f, 0f, 2f), quarter) * Vec3(1f, 0f, 0f))

    @Test
    fun backUndoesATurn() {
        val turn = Turn.about(Vec3(1f, 2f, 3f), 0.7f)
        same(Vec3(0.3f, -0.4f, 1f), turn.back(turn * Vec3(0.3f, -0.4f, 1f)))
    }

    @Test
    fun productAppliesTheRightOneFirst() {
        val a = Turn.about(Vec3(0f, 0f, 1f), quarter)
        val b = Turn.about(Vec3(1f, 0f, 0f), quarter)
        val v = Vec3(0.1f, 0.2f, 0.3f)
        same(a * (b * v), (a * b) * v)
    }
}
