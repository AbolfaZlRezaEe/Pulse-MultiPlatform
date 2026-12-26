package org.abolestan.pulse.query.filter

import org.abolestan.pulse.resources.Res
import org.abolestan.pulse.resources.inspector_unit_bytes
import org.abolestan.pulse.resources.inspector_unit_kilobytes
import org.abolestan.pulse.resources.inspector_unit_megabytes
import org.jetbrains.compose.resources.StringResource

enum class SizeUnit(
    val title: StringResource,
    val bytes: Long,
) {
    BYTES(Res.string.inspector_unit_bytes, 1),
    KILOBYTES(Res.string.inspector_unit_kilobytes, 1000),
    MEGABYTES(Res.string.inspector_unit_megabytes, 1_000_000),
}
