package org.abolestan.pulsios.ui.state

import kotlinx.serialization.Serializable
import org.abolestan.pulsios.query.ConsoleFilters

@Serializable
data class RecentFilters(
    val filters: ConsoleFilters,
    val createdAt: Long,
)
