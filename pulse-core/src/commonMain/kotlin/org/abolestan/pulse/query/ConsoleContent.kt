package org.abolestan.pulse.query

import androidx.compose.runtime.Immutable
import org.abolestan.pulse.model.InspectorEntry

@Immutable
class ConsoleContent(
    val scope: ConsoleScope,
    val entries: List<InspectorEntry>,
    val sections: List<EntrySection>?,
    val otherSessionsCount: Int,
) {
    val sectionIds: List<String> = sections.orEmpty().map { it.id }
}
