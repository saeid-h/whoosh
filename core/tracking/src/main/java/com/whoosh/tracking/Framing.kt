package com.whoosh.tracking

import com.whoosh.game.Stage
import com.whoosh.game.Vec2

/**
 * The 16:9 part of the upright, unmirrored camera picture that the players see. Values are fractions
 * of that picture.
 */
data class Framing(val left: Float, val top: Float, val width: Float, val height: Float) {
    /** Camera fraction to stage, mirroring on the way. */
    fun toStage(x: Float, y: Float) =
        Vec2((1f - (x - left) / width) * Stage.WIDTH, (y - top) / height)

    companion object {
        /** Full width, as high as 16:9 allows, starting at [top] when it fits. */
        fun widest(cameraAspect: Float, top: Float = Float.NaN): Framing {
            val height = (cameraAspect / Stage.WIDTH).coerceAtMost(1f)
            val start = if (top.isNaN()) (1f - height) / 2 else top.coerceIn(0f, 1f - height)
            return Framing(0f, start, 1f, height)
        }

        /**
         * Fits people whose heads are at [headTops] and shoulders [shoulderWidths] apart, leaving
         * room to raise the arms. Keeps the full width: cutting the sides would cost reach.
         */
        fun around(
            cameraAspect: Float,
            headTops: List<Float>,
            shoulderWidths: List<Float>,
        ): Framing {
            if (headTops.isEmpty()) return widest(cameraAspect)
            val highest = headTops.zip(shoulderWidths).minOf { (head, shoulders) ->
                head - shoulders * cameraAspect * ARM_ROOM
            }
            return widest(cameraAspect, highest.coerceAtLeast(0f))
        }

        private const val ARM_ROOM = 0.9f
    }
}
