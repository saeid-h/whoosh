package com.whoosh.play

import com.whoosh.game.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RemoteTest {
    private val left = Target(Vec2(0.5f, 0.44f), 0.125f, 0)
    private val right = Target(Vec2(1.2f, 0.44f), 0.125f, 0)
    private val both = listOf(left, right)

    @Test
    fun aTouchOnAChoiceChoosesIt() = assertEquals(right, pick(both, Vec2(1.25f, 0.4f)))

    @Test
    fun aTouchJustBesideAChoiceStillMeansIt() = assertEquals(left, pick(both, Vec2(0.5f, 0.44f + 0.18f)))

    @Test
    fun aTouchFarFromEveryChoiceChoosesNothing() = assertNull(pick(both, Vec2(0.85f, 0.9f)))

    @Test
    fun nothingToChooseChoosesNothing() = assertNull(pick(emptyList(), Vec2(0.5f, 0.5f)))
}
