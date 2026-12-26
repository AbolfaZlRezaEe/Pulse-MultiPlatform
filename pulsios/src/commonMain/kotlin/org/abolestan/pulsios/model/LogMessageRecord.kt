package org.abolestan.pulsios.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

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
