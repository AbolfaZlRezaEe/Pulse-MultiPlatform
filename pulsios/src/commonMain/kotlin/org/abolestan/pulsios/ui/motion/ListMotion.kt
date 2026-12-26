package org.abolestan.pulsios.ui.motion

import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

internal class ListMotion(private val timeSource: TimeSource = TimeSource.Monotonic) {
    private companion object {
        const val MAXIMUM_CHANGE = 3
        val quietPeriod = 400.milliseconds
    }

    private var count = -1
    private var structure: Any? = null
    private var changedAt: TimeMark? = null

    var isAnimated = false
        private set

    fun update(
        count: Int,
        structure: Any?,
    ) {
        val isFirst = this.count < 0
        val isRestructured = structure != this.structure
        if (count == this.count && !isRestructured) return
        val isQuiet = changedAt?.let { it.elapsedNow() >= quietPeriod } ?: true
        isAnimated = !isFirst && (isRestructured || isQuiet && abs(count - this.count) <= MAXIMUM_CHANGE)
        this.count = count
        this.structure = structure
        changedAt = timeSource.markNow()
    }
}
