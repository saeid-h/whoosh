package com.whoosh.tracking

import kotlin.math.PI
import kotlin.math.abs

/**
 * Steady when the signal is slow, quick when it is fast (Casiez et al., 2012). Plain averaging would
 * either leave jitter in a resting hand or lag behind a swing.
 */
class OneEuroFilter(private val minCutoff: Float, private val beta: Float) {
    private var value = Float.NaN
    private var slope = 0f

    fun filter(x: Float, dt: Float): Float {
        if (value.isNaN() || dt <= 0f) {
            if (value.isNaN()) value = x
            return value
        }
        slope += alpha(SLOPE_CUTOFF, dt) * ((x - value) / dt - slope)
        value += alpha(minCutoff + beta * abs(slope), dt) * (x - value)
        return value
    }

    fun reset() {
        value = Float.NaN
        slope = 0f
    }

    private fun alpha(cutoff: Float, dt: Float): Float {
        val tau = 1f / (2f * PI.toFloat() * cutoff)
        return 1f / (1f + tau / dt)
    }

    private companion object {
        const val SLOPE_CUTOFF = 6f
    }
}
