package org.abolestan.pulse.store

import org.abolestan.pulse.model.LogMessageRecord
import org.abolestan.pulse.model.NetworkTaskRecord
import org.abolestan.pulse.model.SessionRecord

internal class LoadedSessions(
    val sessions: List<SessionRecord>,
    val tasks: List<NetworkTaskRecord>,
    val messages: List<LogMessageRecord>,
)
