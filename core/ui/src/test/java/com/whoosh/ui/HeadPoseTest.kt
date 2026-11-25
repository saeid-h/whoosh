package com.whoosh.ui

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HeadPoseTest {
    private fun body(leftEar: Vec2, rightEar: Vec2, nose: Vec2, seen: Float = 1f): Body {
        val points = MutableList(Joint.COUNT) { Point(Vec2(0.8f, 0.5f), 1f) }
        points[Joint.LEFT_SHOULDER] = Point(Vec2(0.7f, 0.5f), 1f)
        points[Joint.RIGHT_SHOULDER] = Point(Vec2(0.9f, 0.5f), 1f)
        points[Joint.LEFT_EAR] = Point(leftEar, seen)
        points[Joint.RIGHT_EAR] = Point(rightEar, 1f)
        points[Joint.NOSE] = Point(nose, 1f)
        return Body(points)
    }

    private val level = Vec2(0.8f, 0.3f + 0.062f * 0.18f)

    @Test
    fun facingTheCameraIsAllZero() {
        val pose = HeadPose.of(body(Vec2(0.75f, 0.3f), Vec2(0.85f, 0.3f), level))!!
        assertEquals(0f, pose.roll, 0.01f)
        assertEquals(0f, pose.yaw, 0.01f)
        assertEquals(0f, pose.pitch, 0.02f)
        assertEquals(0.062f, pose.radius, 0.001f)
    }

    @Test
    fun turningTiltingAndNoddingHaveTheRightSigns() {
        assertTrue(HeadPose.of(body(Vec2(0.75f, 0.3f), Vec2(0.85f, 0.3f), level + Vec2(0.03f, 0f)))!!.yaw > 0.3f)
        assertTrue(HeadPose.of(body(Vec2(0.75f, 0.28f), Vec2(0.85f, 0.32f), level))!!.roll > 0.3f)
        assertTrue(HeadPose.of(body(Vec2(0.75f, 0.3f), Vec2(0.85f, 0.3f), level + Vec2(0f, 0.03f)))!!.pitch > 0.3f)
    }

    @Test
    fun aTurnedHeadDoesNotShrink() {
        val pose = HeadPose.of(body(Vec2(0.79f, 0.3f), Vec2(0.81f, 0.3f), level))!!
        assertEquals(0.056f, pose.radius, 0.001f)
    }

    @Test
    fun noFaceNoPose() {
        assertNull(HeadPose.of(body(Vec2(0.75f, 0.3f), Vec2(0.85f, 0.3f), level, seen = 0.1f)))
        assertNotNull(HeadPose.of(body(Vec2(0.8f, 0.3f), Vec2(0.8f, 0.3f), level)))
    }
}
