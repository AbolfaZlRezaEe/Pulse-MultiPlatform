package org.abolestan.pulsios.query

import androidx.compose.runtime.Immutable
import org.abolestan.pulsios.model.InspectorEntry
import org.jetbrains.compose.resources.StringResource

@Immutable
internal data class EntrySection(
    val id: String,
    val title: String,
    val titleResource: StringResource? = null,
    val entries: List<InspectorEntry>,
)
