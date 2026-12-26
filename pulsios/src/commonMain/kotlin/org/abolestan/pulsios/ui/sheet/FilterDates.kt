package org.abolestan.pulsios.ui.sheet

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import org.abolestan.pulsios.format.localDateTime

private val datePattern = Regex("""(\d{4})-(\d{1,2})-(\d{1,2})(?:\s+(\d{1,2}):(\d{2}))?""")

internal fun parseFilterDate(text: String): Long? {
    val match = datePattern.matchEntire(text.trim()) ?: return null
    val values = match.groupValues.drop(1).map { it.toIntOrNull() ?: 0 }
    return runCatching {
        LocalDateTime(values[0], values[1], values[2], values[3], values[4])
            .toInstant(TimeZone.currentSystemDefault())
            .toEpochMilliseconds()
    }.getOrNull()
}

internal fun filterDateText(millis: Long): String {
    val time = localDateTime(millis)
    fun pad(value: Int) = value.toString().padStart(2, '0')
    return "${time.date} ${pad(time.hour)}:${pad(time.minute)}"
}

internal fun startOfDay(date: LocalDate): Long = date.atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds()
