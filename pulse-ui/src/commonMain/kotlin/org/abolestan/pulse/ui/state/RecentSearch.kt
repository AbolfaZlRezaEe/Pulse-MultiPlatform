package org.abolestan.pulse.ui.state

import kotlinx.serialization.Serializable
import org.abolestan.pulse.query.filter.StringOptions

@Serializable
data class RecentSearch(
    val term: String,
    val options: StringOptions = StringOptions(),
)
