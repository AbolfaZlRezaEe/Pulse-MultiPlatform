package org.abolestan.pulsios.link

import kotlinx.serialization.json.Json

internal object ViewerProtocol {
    const val VERSION = 1
    const val SERVICE_TYPE = "_pulsios._tcp"
    const val DEFAULT_PORT = 47_632
    const val HANDSHAKE_FRAME_LIMIT = 4_096
    const val PAIRING_FRAME_LIMIT = 65_536
    const val FRAME_LIMIT = 24 * 1_048_576
    const val BODY_LIMIT = 16 * 1_048_576
    const val NAME_LIMIT = 80
    const val HANDSHAKE_TIMEOUT_MILLIS = 10_000L
    const val PAIRING_TIMEOUT_MILLIS = 90_000L
    const val PING_INTERVAL_MILLIS = 5_000L
    const val SILENCE_TIMEOUT_MILLIS = 20_000L

    private val identifier = Regex("[A-Za-z0-9-]{1,64}")
    private val fileName = Regex("[A-Za-z0-9_-][A-Za-z0-9._-]{0,127}")

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun isIdentifier(value: String): Boolean = identifier.matches(value)

    fun isFileName(value: String): Boolean = fileName.matches(value)

    fun name(value: String): String = value.filterNot { it.isISOControl() }.trim().take(NAME_LIMIT)
}
