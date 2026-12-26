package org.abolestan.pulsios.store

/**
 * Limits of a store. Sizes are in bytes.
 *
 * @property sizeLimit size of all sessions. Old sessions, then old bodies, are removed over it.
 * @property bodySizeLimit larger bodies are not stored.
 * @property streamEventLimit events kept for an open stream.
 * @property streamPayloadLimit longer stream payloads are cut.
 * @property streamSizeLimit stream size kept for an open stream.
 * @property maxAgeMillis older sessions are removed.
 */
internal data class StoreConfiguration(
    val sizeLimit: Long = 256L * 1_000_000,
    val bodySizeLimit: Long = 8L * 1_048_576,
    val streamEventLimit: Int = 10_000,
    val streamPayloadLimit: Long = 262_144,
    val streamSizeLimit: Long = 8L * 1_048_576,
    val maxAgeMillis: Long = 14L * 86_400_000,
)
