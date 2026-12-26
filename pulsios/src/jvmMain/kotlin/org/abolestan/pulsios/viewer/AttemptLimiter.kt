package org.abolestan.pulsios.viewer

import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

internal class AttemptLimiter(
    private val limit: Int,
) {
    private companion object {
        val WINDOW = 1.minutes
        const val HOST_LIMIT = 256
    }

    private val attempts = LinkedHashMap<String, MutableList<TimeSource.Monotonic.ValueTimeMark>>()

    fun allows(host: String): Boolean {
        val recent = attempts.getOrPut(host) { mutableListOf() }
        recent.removeAll { it.elapsedNow() > WINDOW }
        if (attempts.size > HOST_LIMIT) attempts.remove(attempts.keys.first())
        return recent.size < limit
    }

    fun record(host: String) {
        attempts.getOrPut(host) { mutableListOf() } += TimeSource.Monotonic.markNow()
    }
}
