package org.abolestan.pulsios.display

import androidx.compose.runtime.Immutable

/** Layout of a list row: header, content and footer. */
@Immutable
data class ListDisplaySettings(
    val header: HeaderSettings = HeaderSettings(),
    val content: ContentSettings = ContentSettings(),
    val footer: FooterSettings = FooterSettings(),
)
