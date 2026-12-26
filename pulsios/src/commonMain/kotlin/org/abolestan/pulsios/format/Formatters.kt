package org.abolestan.pulsios.format

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.time.Instant

private const val PRECISE_DIGITS = 3
private val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

internal fun decimal(
    value: Double,
    digits: Int,
): String {
    val factor = 10.0.pow(digits)
    val scaled = (abs(value) * factor).roundToLong()
    val divisor = factor.toLong()
    val sign = if (value < 0 && scaled != 0L) "-" else ""
    if (digits == 0) return "$sign$scaled"
    return "$sign${scaled / divisor}.${(scaled % divisor).toString().padStart(digits, '0')}"
}

internal fun formatDuration(
    millis: Long,
    isPrecise: Boolean = false,
): String {
    val seconds = millis / 1000.0
    return when {
        seconds < 0.95 -> "${decimal(millis.toDouble(), if (isPrecise) 1 else 0)} ms"
        seconds < 200 -> "${decimal(seconds, if (isPrecise) PRECISE_DIGITS else 1)} s"
        seconds < 12_000 -> "${decimal(seconds / 60, 1)} min"
        else -> "${decimal(seconds / 3600, 1)} h"
    }
}

internal fun formatBytes(bytes: Long): String = when {
    bytes == 0L -> "Zero KB"
    bytes == 1L -> "1 byte"
    bytes < 1000 -> "$bytes bytes"
    bytes < 999_500 -> "${(bytes / 1000.0).roundToLong()} KB"
    bytes < 999_950_000 -> "${trimmed(bytes / 1_000_000.0, 1)} MB"
    else -> "${trimmed(bytes / 1_000_000_000.0, 2)} GB"
}

private fun trimmed(
    value: Double,
    digits: Int,
): String = decimal(value, digits).trimEnd('0').trimEnd('.')

internal fun localDateTime(millis: Long): LocalDateTime =
    Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())

private fun Int.twoDigits(): String = toString().padStart(2, '0')

internal fun formatTimestamp(millis: Long): String {
    val time = localDateTime(millis)
    val fraction = (time.nanosecond / 1_000_000).toString().padStart(PRECISE_DIGITS, '0')
    return "${time.hour.twoDigits()}:${time.minute.twoDigits()}:${time.second.twoDigits()}.$fraction"
}

internal fun formatShortDate(millis: Long): String {
    val time = localDateTime(millis)
    return "${monthNames[time.month.number - 1]} ${time.day}, ${time.year}"
}

internal fun formatDateTime(millis: Long): String {
    val time = localDateTime(millis)
    val hour = (time.hour % 12).let { if (it == 0) 12 else it }
    val period = if (time.hour < 12) "AM" else "PM"
    return "${formatShortDate(millis)} at $hour:${time.minute.twoDigits()}:${time.second.twoDigits()} $period"
}

internal fun formatFileDate(millis: Long): String {
    val time = localDateTime(millis)
    return "${time.year}-${time.month.number.twoDigits()}-${time.day.twoDigits()}-" +
        "${time.hour.twoDigits()}-${time.minute.twoDigits()}"
}

internal fun formatIsoDate(millis: Long): String = Instant.fromEpochMilliseconds(millis).toString()
