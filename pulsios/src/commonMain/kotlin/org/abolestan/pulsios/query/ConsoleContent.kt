package org.abolestan.pulsios.query

import androidx.compose.runtime.Immutable
import org.abolestan.pulsios.model.InspectorEntry

@Immutable
internal class ConsoleContent(
    val scope: ConsoleScope,
    val entries: List<InspectorEntry>,
    val sections: List<EntrySection>?,
    val otherSessionsCount: Int,
) {
    val sectionIds: List<String> = sections.orEmpty().map { it.id }
}
