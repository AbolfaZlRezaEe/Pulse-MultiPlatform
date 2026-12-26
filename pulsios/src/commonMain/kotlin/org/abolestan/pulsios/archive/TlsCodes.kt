package org.abolestan.pulsios.archive

internal object TlsCodes {
    private const val HEX_PREFIX = "0x"
    private const val HEX_RADIX = 16
    private const val TLS_1_2 = 0x0303L
    private const val TLS_1_3 = 0x0304L
    private val suites = mapOf(
        "TLS_AES_128_GCM_SHA256" to 0x1301L,
        "TLS_AES_256_GCM_SHA384" to 0x1302L,
        "TLS_CHACHA20_POLY1305_SHA256" to 0x1303L,
        "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256" to 0xC02BL,
        "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384" to 0xC02CL,
        "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256" to 0xC02FL,
        "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384" to 0xC030L,
        "TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256" to 0xCCA8L,
        "TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256" to 0xCCA9L,
    )

    fun suite(name: String?): Long = suites[name]
        ?: name?.takeIf { it.startsWith(HEX_PREFIX) }?.drop(HEX_PREFIX.length)?.toLongOrNull(HEX_RADIX)
        ?: 0

    fun suiteName(code: Long): String? = when (code) {
        0L -> null
        else -> suites.entries.firstOrNull { it.value == code }?.key ?: hex(code)
    }

    fun version(name: String?): Long = when {
        name == null -> 0
        "1.3" in name -> TLS_1_3
        "1.2" in name -> TLS_1_2
        else -> name.removePrefix(HEX_PREFIX).toLongOrNull(HEX_RADIX) ?: 0
    }

    fun versionName(code: Long): String? = when (code) {
        0L -> null
        TLS_1_2 -> "TLS 1.2"
        TLS_1_3 -> "TLS 1.3"
        else -> hex(code)
    }

    private fun hex(code: Long): String = HEX_PREFIX + code.toString(HEX_RADIX).uppercase().padStart(4, '0')
}
