package org.abolestan.pulsios.capture

import org.abolestan.pulsios.model.LogLevel

/** A log message before it is stored, passed to `NetworkRecorder.log`. */
class LogRecord(
    val level: LogLevel,
    val label: String,
    val text: String,
    val metadata: Map<String, String> = emptyMap(),
    val throwable: Throwable? = null,
    val callSite: Throwable? = null,
)
