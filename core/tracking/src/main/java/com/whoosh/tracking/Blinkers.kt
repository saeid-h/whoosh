package com.whoosh.tracking

import java.nio.ByteBuffer
import kotlin.math.ceil

/** A part of a picture as fractions of it, from the top left. */
data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * Greys out all of a follower's small copy but where its player was. A one-person model takes whoever
 * it sees best; with blinkers, someone beside the player is not there to be taken (ADR 0012).
 */
object Blinkers {
    /** [pixels] holds [width] by [height] RGBA, row by row from the top. */
    fun cover(pixels: ByteBuffer, width: Int, height: Int, keep: Box) {
        val grey = ByteArray(width * 4) { if (it % 4 == 3) -1 else GREY }
        val left = (keep.left * width).toInt().coerceIn(0, width)
        val right = ceil(keep.right * width).toInt().coerceIn(left, width)
        val top = (keep.top * height).toInt().coerceIn(0, height)
        val bottom = ceil(keep.bottom * height).toInt().coerceIn(top, height)
        val out = pixels.duplicate()
        fun fill(from: Int, count: Int) {
            if (count <= 0) return
            out.position(from * 4)
            out.put(grey, 0, count * 4)
        }
        for (row in 0 until height) {
            val start = row * width
            if (row < top || row >= bottom) {
                fill(start, width)
            } else {
                fill(start, left)
                fill(start + right, width - right)
            }
        }
    }

    /** Mid-grey: nothing in it for the model to find. */
    private const val GREY: Byte = 0x80.toByte()
}
