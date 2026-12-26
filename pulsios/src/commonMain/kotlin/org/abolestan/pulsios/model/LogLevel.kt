package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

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
