package org.abolestan.pulse.search

import androidx.compose.runtime.Immutable

@Immutable
class SearchOutput(
    val rows: List<SearchRow>,
    val resultCount: Int,
    val newResultCount: Int,
)
