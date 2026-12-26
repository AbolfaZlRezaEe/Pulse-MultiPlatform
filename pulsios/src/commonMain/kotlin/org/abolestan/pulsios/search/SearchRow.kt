package org.abolestan.pulsios.search

import androidx.compose.runtime.Immutable
import org.abolestan.pulsios.model.InspectorEntry

@Immutable
internal sealed interface SearchRow {
    val key: String

    data class Entry(
        val entry: InspectorEntry,
        val urlRanges: List<IntRange>,
        val isLast: Boolean,
    ) : SearchRow {
        override val key: String get() = entry.id
    }

    data class Occurrence(
        val taskId: String,
        val occurrence: SearchOccurrence,
        val isLast: Boolean,
    ) : SearchRow {
        override val key: String get() = "$taskId:${occurrence.scope.name}:${occurrence.line}"
    }
}
