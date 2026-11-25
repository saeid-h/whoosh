package com.whoosh.render

/**
 * Where a point of the output comes from in the camera buffer, as `buffer = m * (u, v, 1)`. Output
 * and buffer both run 0..1 with y down. Kept apart from GL so that it can be tested.
 */
class PictureMap private constructor(val m: FloatArray) {
    fun apply(u: Float, v: Float) =
        floatArrayOf(m[0] * u + m[1] * v + m[2], m[3] * u + m[4] * v + m[5])

    /** Column-major, for a mat3 uniform. */
    fun columns() = floatArrayOf(m[0], m[3], 0f, m[1], m[4], 0f, m[2], m[5], 1f)

    companion object {
        /**
         * [rotation] is how far the buffer must turn clockwise to be upright. The crop is a part of
         * the upright, unmirrored picture.
         */
        fun of(
            rotation: Int,
            left: Float,
            top: Float,
            width: Float,
            height: Float,
            mirror: Boolean,
        ): PictureMap {
            // output -> upright
            val xu = if (mirror) -width else width
            val x0 = if (mirror) left + width else left
            // upright -> buffer
            return PictureMap(
                when (rotation) {
                    0 -> floatArrayOf(xu, 0f, x0, 0f, height, top)
                    90 -> floatArrayOf(0f, height, top, -xu, 0f, 1 - x0)
                    180 -> floatArrayOf(-xu, 0f, 1 - x0, 0f, -height, 1 - top)
                    270 -> floatArrayOf(0f, -height, 1 - top, xu, 0f, x0)
                    else -> error("rotation $rotation")
                }
            )
        }
    }
}
