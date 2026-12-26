package org.abolestan.pulsios.format

internal class StyledContent(
    val text: String,
    val spans: SpanList = SpanList(),
    val isFoldable: Boolean = false,
)
