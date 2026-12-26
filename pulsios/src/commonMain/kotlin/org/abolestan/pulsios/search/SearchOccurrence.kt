package org.abolestan.pulsios.search

import androidx.compose.runtime.Immutable

@Immutable
internal data class SearchOccurrence(
    val scope: SearchScope,
    val line: Int,
    val column: Int,
    val matchCount: Int,
    val prefix: String,
    val match: String,
    val suffix: String,
    val matchIndex: Int,
)
