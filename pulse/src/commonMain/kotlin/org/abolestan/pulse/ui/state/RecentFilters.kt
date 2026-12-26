package org.abolestan.pulse.ui.state

import kotlinx.serialization.Serializable
import org.abolestan.pulse.query.ConsoleFilters

@Serializable
data class RecentFilters(
    val filters: ConsoleFilters,
    val createdAt: Long,
)
