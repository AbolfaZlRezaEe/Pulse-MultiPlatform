package org.abolestan.pulsios.store

import androidx.compose.runtime.Immutable
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord

@Immutable
data class InspectorSnapshot(
    val currentSessionId: String = "",
    val sessions: List<SessionRecord> = emptyList(),
    val tasks: List<NetworkTaskRecord> = emptyList(),
    val messages: List<LogMessageRecord> = emptyList(),
)
