package com.whoosh.tracking

import com.whoosh.game.Body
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

    /** Stage units back to a fraction of the camera picture. */
    fun toCamera(at: Vec2) = Vec2(left + (1f - at.x / Stage.WIDTH) * width, top + at.y * height)

    /**
     * Three overlapping squares across this view, in which everybody is searched for. Given the whole
     * wide view, the model squeezes it square and finds nobody.
     */
    fun squares(cameraAspect: Float): List<Framing> {
        val side = height / cameraAspect
        return listOf(0f, (width - side) / 2, width - side).map { Framing(left + it, top, side, height) }
    }

    /**
     * The square around [body] that its follower looks at next, as a part of the camera picture: room
     * for the arms and for a step, but little for anybody else. It may reach past the view, never past
     * the camera's picture.
     */
    fun follow(body: Body, cameraAspect: Float): Framing {
        val xs = body.points.map { it.at.x }
        val ys = body.points.map { it.at.y }
        val middle = Vec2((xs.min() + xs.max()) / 2, (ys.min() + ys.max()) / 2)
        val wanted = maxOf(xs.max() - xs.min(), ys.max() - ys.min(), body.scale * LEAST) * ROOM
        // Stage units are as wide as they are high, so a square on the stage is one in the camera.
        val high = (wanted * height).coerceAtMost(1f).coerceAtMost(cameraAspect)
        val wide = high / cameraAspect
        val centre = toCamera(middle)
        return Framing(
            (centre.x - wide / 2).coerceIn(0f, 1f - wide),
            (centre.y - high / 2).coerceIn(0f, 1f - high),
            wide,
            high,
        )
    }

    /**
     * The part of [crop] its follower may see, as fractions of [crop]: around where [body] was in this
     * view, with [margin] shoulder widths all round for the arms and a step. The rest is greyed out, so
     * that someone beside the player is not there for the follower to take (ADR 0012).
     */
    fun keep(body: Body, crop: Framing, margin: Float): Box {
        val corners = body.points.map { toCamera(it.at) }
        val padX = body.scale * margin * width / Stage.WIDTH
        val padY = body.scale * margin * height
        fun x(at: Float) = ((at - crop.left) / crop.width).coerceIn(0f, 1f)
        fun y(at: Float) = ((at - crop.top) / crop.height).coerceIn(0f, 1f)
        return Box(
            x(corners.minOf { it.x } - padX), y(corners.minOf { it.y } - padY),
            x(corners.maxOf { it.x } + padX), y(corners.maxOf { it.y } + padY),
        )
    }

    companion object {
        /**
         * A follower's square is this much bigger than the body, arms included. A body with its arms
         * out is about as wide as it is high, so at play distance the square still spans half the
         * picture, and someone right beside the player is in it too.
         */
        private const val ROOM = 1.3f

        /** And at least this many shoulder widths, for someone curled up or half seen. */
        private const val LEAST = 4f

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
