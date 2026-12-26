package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** Severity of a log message, from the least to the most severe. */
@Serializable
enum class LogLevel {
    TRACE,
    DEBUG,
    INFO,
    NOTICE,
    WARNING,
    ERROR,
    CRITICAL,
}
