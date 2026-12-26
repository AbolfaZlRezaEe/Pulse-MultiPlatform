package org.abolestan.pulsios.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import org.abolestan.pulsios.InternalPulsiosApi

/**
 * A stored log message.
 *
 * @property createdAt time in milliseconds since the epoch.
 * @property text the message, followed by the stack trace if an error was logged. Already redacted.
 */
@InternalPulsiosApi
@Immutable
@Serializable
data class LogMessageRecord(
    val id: String,
    val sessionId: String,
    val createdAt: Long,
    val level: LogLevel,
    val label: String,
    val text: String,
    val isPinned: Boolean = false,
    val file: String = "",
    val function: String = "",
    val line: Int = 0,
    val metadata: Map<String, String> = emptyMap(),
)
