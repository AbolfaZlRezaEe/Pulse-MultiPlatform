package org.abolestan.pulse.query.filter

import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_unit_milliseconds
import org.abolestan.pulse.resources.inspector_unit_minutes
import org.abolestan.pulse.resources.inspector_unit_seconds
import org.jetbrains.compose.resources.StringResource

enum class DurationUnit(
    val title: StringResource,
    val millis: Long,
) {
    MINUTES(Res.string.inspector_unit_minutes, 60_000),
    SECONDS(Res.string.inspector_unit_seconds, 1000),
    MILLISECONDS(Res.string.inspector_unit_milliseconds, 1),
}
