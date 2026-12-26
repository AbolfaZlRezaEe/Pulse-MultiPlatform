package org.abolestan.pulsios.search

import org.abolestan.pulsios.model.InspectorEntry

internal data class SearchResult(
    val entry: InspectorEntry,
    val urlRanges: List<IntRange>,
    val occurrences: List<SearchOccurrence>,
)
