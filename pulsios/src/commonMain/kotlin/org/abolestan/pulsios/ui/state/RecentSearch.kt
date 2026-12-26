package org.abolestan.pulsios.ui.state

import kotlinx.serialization.Serializable
import org.abolestan.pulsios.query.filter.StringOptions

@Serializable
data class RecentSearch(
    val term: String,
    val options: StringOptions = StringOptions(),
)
