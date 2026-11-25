package com.whoosh.tracking

import com.whoosh.game.Player
import com.whoosh.game.Tracked
import com.whoosh.game.Vec2
import java.io.StringWriter
import org.junit.Assert.assertEquals
import org.junit.Test

class SkeletonTapeTest {
    @Test
    fun whatIsWrittenCanBeReadBack() {
        val out = StringWriter()
        val child = person(0.5f, leftWrist = Vec2(0.31f, 0.62f), wristSeen = 0.37f)
        SkeletonTape.write(out, Tracked(123L, listOf(Player(0, child, null, null))))
        SkeletonTape.write(out, Tracked(456L, emptyList()))
        val tape = SkeletonTape.read(out.toString().reader().buffered())
        assertEquals(listOf(123L, 456L), tape.map { it.timeNs })
        assertEquals(listOf(1, 0), tape.map { it.bodies.size })
        child.points.zip(tape[0].bodies[0].points).forEach { (a, b) ->
            assertEquals(a.at.x, b.at.x, 0.0001f)
            assertEquals(a.at.y, b.at.y, 0.0001f)
            assertEquals(a.seen, b.seen, 0.005f)
        }
    }
}
