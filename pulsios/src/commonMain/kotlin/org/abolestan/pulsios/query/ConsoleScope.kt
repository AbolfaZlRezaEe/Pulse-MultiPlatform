package org.abolestan.pulsios.query

import androidx.compose.runtime.Immutable

@Immutable
internal data class ConsoleScope(
    val mode: ConsoleMode,
    val filters: ConsoleFilters,
    val sessions: Set<String>,
    val isOnlyErrors: Boolean,
)
