package org.abolestan.pulsios.store

import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.NetworkTaskRecord
import org.abolestan.pulsios.model.SessionRecord

internal class LoadedSessions(
    val sessions: List<SessionRecord>,
    val tasks: List<NetworkTaskRecord>,
    val messages: List<LogMessageRecord>,
)
