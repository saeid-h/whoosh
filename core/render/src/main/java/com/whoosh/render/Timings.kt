package com.whoosh.render

/** Recent durations in milliseconds, for the performance log. */
class Timings(private val capacity: Int = 600) {
    private val values = ArrayDeque<Float>()

    @Synchronized
    fun add(ms: Float) {
        values.addLast(ms)
        if (values.size > capacity) values.removeFirst()
    }

    @Synchronized
    fun percentile(p: Float): Float {
        if (values.isEmpty()) return 0f
        val sorted = values.sorted()
        return sorted[((sorted.size - 1) * p).toInt()]
    }

    @Synchronized fun share(aboveMs: Float): Float =
        if (values.isEmpty()) 0f else values.count { it > aboveMs }.toFloat() / values.size

    @Synchronized fun average(): Float = if (values.isEmpty()) 0f else values.average().toFloat()

    @Synchronized fun clear() = values.clear()
}
