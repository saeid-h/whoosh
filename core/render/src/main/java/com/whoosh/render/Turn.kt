package com.whoosh.render

import kotlin.math.cos
import kotlin.math.sin

/** A rotation, as rows of a 3x3 matrix. */
class Turn private constructor(private val r: FloatArray) {
    operator fun times(v: Vec3) = Vec3(
        r[0] * v.x + r[1] * v.y + r[2] * v.z,
        r[3] * v.x + r[4] * v.y + r[5] * v.z,
        r[6] * v.x + r[7] * v.y + r[8] * v.z,
    )

    /** First [o], then this. */
    operator fun times(o: Turn): Turn = Turn(
        FloatArray(9) { i ->
            val row = i / 3 * 3
            val col = i % 3
            r[row] * o.r[col] + r[row + 1] * o.r[col + 3] + r[row + 2] * o.r[col + 6]
        }
    )

    fun back(v: Vec3) = Vec3(
        r[0] * v.x + r[3] * v.y + r[6] * v.z,
        r[1] * v.x + r[4] * v.y + r[7] * v.z,
        r[2] * v.x + r[5] * v.y + r[8] * v.z,
    )

    fun columns() = floatArrayOf(r[0], r[3], r[6], r[1], r[4], r[7], r[2], r[5], r[8])

    companion object {
        val NONE = Turn(floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f))

        fun about(axis: Vec3, angle: Float): Turn {
            val a = axis.unit()
            val c = cos(angle)
            val s = sin(angle)
            val k = 1 - c
            return Turn(
                floatArrayOf(
                    c + a.x * a.x * k, a.x * a.y * k - a.z * s, a.x * a.z * k + a.y * s,
                    a.y * a.x * k + a.z * s, c + a.y * a.y * k, a.y * a.z * k - a.x * s,
                    a.z * a.x * k - a.y * s, a.z * a.y * k + a.x * s, c + a.z * a.z * k,
                )
            )
        }
    }
}
