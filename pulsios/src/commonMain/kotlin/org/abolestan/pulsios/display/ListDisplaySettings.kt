package org.abolestan.pulsios.display

import androidx.compose.runtime.Immutable

@Immutable
data class ListDisplaySettings(
    val header: HeaderSettings = HeaderSettings(),
    val content: ContentSettings = ContentSettings(),
    val footer: FooterSettings = FooterSettings(),
)
