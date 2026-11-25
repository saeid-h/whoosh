package com.whoosh.ui

import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Player
import com.whoosh.game.Vec2
import com.whoosh.render.CapePass
import com.whoosh.render.CutOut
import kotlin.math.exp
import kotlin.math.sin

/** The players' capes, behind them. Draw on the drawing thread, before anything the players wear. */
class Capes {
    private val pass = CapePass()
    private val cloths = HashMap<Int, CapeCloth>()

    /** The people in the picture that is shown from now on. */
    fun people(found: List<CutOut>) = pass.people(found)

    fun draw(kit: Kit, players: List<Player>, dt: Float, now: Float) {
        cloths.keys.retainAll(players.map { it.slot }.toSet())
        for (player in players) {
            val cloth = cloths.getOrPut(player.slot) { CapeCloth() }
            cloth.update(player.body, dt, now)
            pass.draw(cloth.left, cloth.right, kit.hero(player.slot).suit)
        }
    }

    fun release() = pass.release()
}

/** Two hanging edges that trail behind the shoulders. Each point follows the one above it, later. */
internal class CapeCloth {
    var left = emptyList<Vec2>()
        private set
    var right = emptyList<Vec2>()
        private set

    fun update(body: Body, dt: Float, now: Float) {
        val ends = listOf(body[Joint.LEFT_SHOULDER].at, body[Joint.RIGHT_SHOULDER].at).sortedBy { it.x }
        val lift = Vec2(0f, -SHOULDER * body.scale)
        left = hang(left, ends[0] + lift, -1f, body.scale, dt, now)
        right = hang(right, ends[1] + lift, 1f, body.scale, dt, now)
    }

    private fun hang(old: List<Vec2>, top: Vec2, side: Float, scale: Float, dt: Float, now: Float): List<Vec2> {
        val link = Vec2(side * FLARE / LINKS, LENGTH / LINKS) * scale
        val out = ArrayList<Vec2>(LINKS + 1)
        out += top
        for (i in 1..LINKS) {
            val breeze = sin(now * 2.2f + i * 0.7f + side) * BREEZE * scale * i / LINKS
            val want = out[i - 1] + link + Vec2(breeze, 0f)
            val was = old.getOrNull(i) ?: want
            val moved = was + (want - was) * (1 - exp(-dt * (QUICK - SLOWER * i)))
            // Cloth does not stretch much, however fast the player moves.
            val way = moved - out[i - 1]
            val most = link.length * STRETCH
            out += if (way.length > most) out[i - 1] + way * (most / way.length) else moved
        }
        return out
    }

    private companion object {
        /** In shoulder widths. */
        const val SHOULDER = 0.08f
        const val LENGTH = 2.0f
        const val FLARE = 0.75f
        const val BREEZE = 0.012f

        const val LINKS = 7
        const val STRETCH = 1.15f
        const val QUICK = 26f
        const val SLOWER = 2.2f
    }
}
