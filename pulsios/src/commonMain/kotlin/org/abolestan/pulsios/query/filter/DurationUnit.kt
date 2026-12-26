package org.abolestan.pulsios.query.filter

import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_unit_milliseconds
import org.abolestan.pulsios.resources.inspector_unit_minutes
import org.abolestan.pulsios.resources.inspector_unit_seconds
import org.jetbrains.compose.resources.StringResource

internal enum class DurationUnit(
    val title: StringResource,
    val millis: Long,
) {
    MINUTES(Res.string.inspector_unit_minutes, 60_000),
    SECONDS(Res.string.inspector_unit_seconds, 1000),
    MILLISECONDS(Res.string.inspector_unit_milliseconds, 1),
}
