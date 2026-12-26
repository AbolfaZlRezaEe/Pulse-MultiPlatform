package org.abolestan.pulse.store

import androidx.compose.runtime.Immutable
import org.abolestan.pulse.model.LogMessageRecord
import org.abolestan.pulse.model.NetworkTaskRecord
import org.abolestan.pulse.model.SessionRecord

@Immutable
data class InspectorSnapshot(
    val currentSessionId: String = "",
    val sessions: List<SessionRecord> = emptyList(),
    val tasks: List<NetworkTaskRecord> = emptyList(),
    val messages: List<LogMessageRecord> = emptyList(),
)
