package org.abolestan.pulsios.query.filter

internal class ValueRange(
    minimum: String,
    maximum: String,
    multiplier: Long,
) {
    private val lower = minimum.trim().toDoubleOrNull()?.times(multiplier)
    private val upper = maximum.trim().toDoubleOrNull()?.times(multiplier)

    operator fun contains(value: Long): Boolean =
        (lower == null || value >= lower) && (upper == null || value <= upper)
}
