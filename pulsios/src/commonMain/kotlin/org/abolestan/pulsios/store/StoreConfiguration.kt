package org.abolestan.pulsios.store

data class StoreConfiguration(
    val sizeLimit: Long = 256L * 1_000_000,
    val bodySizeLimit: Long = 8L * 1_048_576,
    val streamEventLimit: Int = 10_000,
    val streamPayloadLimit: Long = 262_144,
    val streamSizeLimit: Long = 8L * 1_048_576,
    val maxAgeMillis: Long = 14L * 86_400_000,
)
