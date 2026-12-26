package org.abolestan.pulsios.query.filter

import org.abolestan.pulsios.resources.Res
import org.abolestan.pulsios.resources.inspector_unit_bytes
import org.abolestan.pulsios.resources.inspector_unit_kilobytes
import org.abolestan.pulsios.resources.inspector_unit_megabytes
import org.jetbrains.compose.resources.StringResource

internal enum class SizeUnit(
    val title: StringResource,
    val bytes: Long,
) {
    BYTES(Res.string.inspector_unit_bytes, 1),
    KILOBYTES(Res.string.inspector_unit_kilobytes, 1000),
    MEGABYTES(Res.string.inspector_unit_megabytes, 1_000_000),
}
