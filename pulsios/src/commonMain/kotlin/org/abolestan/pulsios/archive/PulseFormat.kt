package org.abolestan.pulsios.archive

import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.FetchType
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.model.TaskType

internal object PulseFormat {
    const val STORE_VERSION = "3.7.0"
    const val INFO_KEY = "info"
    const val DATABASE_KEY = "database"
    const val NETWORK_LABEL = "network"
    const val PACKAGE_DATABASE = "logs.sqlite"
    const val PACKAGE_BLOBS = "blobs"
    private const val REFERENCE_DATE_MILLIS = 978_307_200_000L
    private const val MILLIS = 1000.0
    private val fetchTypes = listOf(
        FetchType.UNKNOWN,
        FetchType.NETWORK_LOAD,
        FetchType.SERVER_PUSH,
        FetchType.LOCAL_CACHE,
    )

    fun date(millis: Long): Double = (millis - REFERENCE_DATE_MILLIS) / MILLIS

    fun millis(date: Double): Long = kotlin.math.round(date * MILLIS).toLong() + REFERENCE_DATE_MILLIS

    fun level(level: LogLevel): Long = level.ordinal + 1L

    fun level(value: Long): LogLevel = LogLevel.entries.getOrNull(value.toInt() - 1) ?: LogLevel.DEBUG

    fun state(state: TaskState): Long = state.ordinal + 1L

    fun state(value: Long): TaskState = TaskState.entries.getOrNull(value.toInt() - 1) ?: TaskState.PENDING

    fun taskType(type: TaskType): Long = type.ordinal.toLong()

    fun taskType(value: Long): TaskType = TaskType.entries.getOrNull(value.toInt()) ?: TaskType.DATA

    fun fetchType(type: FetchType): Long = fetchTypes.indexOf(type).toLong()

    fun fetchType(value: Long): FetchType = fetchTypes.getOrNull(value.toInt()) ?: FetchType.UNKNOWN

    fun keyValueText(values: Map<String, String>): String? = values.entries
        .sortedBy { it.key }
        .joinToString("\n") { "${it.key}: ${it.value.replace('\n', ' ')}" }
        .ifEmpty { null }

    fun keyValues(text: String?): Map<String, String> = text.orEmpty().lineSequence()
        .filter { ':' in it }
        .associate { it.substringBefore(':') to it.substringAfter(':').trimStart() }
}
