package com.whoosh.freeze

import com.whoosh.game.Joint
import com.whoosh.game.Level
import com.whoosh.game.Vec2
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LikenessTest {
    private val kid = Feel.of(Level.KID).let { Likeness(it.tolerance, it.judgeLean) }
    private val hero = Feel.of(Level.HERO).let { Likeness(it.tolerance, it.judgeLean) }

    @Test
    fun everyPoseIsStruckByAChildAndAParentAlike() {
        for (pose in Shape.of(Level.HERO)) for (size in listOf(0.12f, 0.26f)) {
            assertTrue("$pose $size", hero.matches(dancer(pose, size = size), pose))
        }
    }

    @Test
    fun noPoseCanBeMistakenForAnother() {
        for ((level, likeness) in listOf(Level.KID to kid, Level.HERO to hero)) {
            val poses = Shape.of(level)
            for (a in poses) for (b in poses) if (a != b) assertFalse("$level: $a as $b", likeness.matches(dancer(a), b))
        }
    }

    @Test
    fun standingWithArmsDownIsNoPose() {
        for (pose in Shape.of(Level.HERO)) assertFalse("$pose", kid.matches(dancer(resting), pose))
    }

    @Test
    fun aKidMayBeRoughlyRightAndAHeroMustBeCloser() {
        val star = Shape.STAR.pose
        assertTrue(kid.matches(dancer(star.turned(25f)), star))
        assertFalse(hero.matches(dancer(star.turned(35f)), star))
    }

    @Test
    fun aHandNotSeenIsNotJudgedButTwoAre() {
        val rocket = Shape.ROCKET.pose
        assertTrue(kid.matches(dancer(rocket, Vec2(0.9f, 0.4f), 0.2f, Joint.LEFT_WRIST), rocket))
        assertFalse(kid.matches(dancer(rocket, Vec2(0.9f, 0.4f), 0.2f, *WRISTS), rocket))
    }

    @Test
    fun aHeroMustTipOverForATeapot() {
        val teapot = Shape.TEAPOT.pose
        val upright = teapot.copy(lean = 0f)
        assertTrue(hero.matches(dancer(teapot), teapot))
        assertFalse(hero.matches(dancer(upright), teapot))
        assertTrue("a kid's lean is not judged", kid.matches(dancer(upright), teapot))
    }

    @Test
    fun theOtherWayRoundIsAnotherPose() {
        val point = Shape.POINT.pose
        assertFalse(kid.matches(dancer(point.mirrored()), point))
    }
}
