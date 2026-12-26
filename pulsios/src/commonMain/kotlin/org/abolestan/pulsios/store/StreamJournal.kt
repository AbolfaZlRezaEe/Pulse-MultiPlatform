package org.abolestan.pulsios.store

import okio.BufferedSink
import org.abolestan.pulsios.model.stream.StreamEventRecord

internal class StreamJournal(
    var sink: BufferedSink,
) {
    val events = ArrayDeque<StreamEventRecord>()
    var size = 0L
        private set

    fun add(event: StreamEventRecord) {
        events.addLast(event)
        size += contentSize(event)
    }

    fun dropOldestHalf() {
        val eventTarget = events.size / 2
        val sizeTarget = size / 2
        while (events.size > 1 && (events.size > eventTarget || size > sizeTarget)) {
            size -= contentSize(events.removeFirst())
        }
    }

    private fun contentSize(event: StreamEventRecord): Long = event.text.length + (event.binary?.length ?: 0).toLong()
}
