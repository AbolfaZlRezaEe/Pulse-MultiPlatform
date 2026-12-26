package org.abolestan.pulse.search

import org.abolestan.pulse.model.InspectorEntry

data class SearchResult(
    val entry: InspectorEntry,
    val urlRanges: List<IntRange>,
    val occurrences: List<SearchOccurrence>,
)
