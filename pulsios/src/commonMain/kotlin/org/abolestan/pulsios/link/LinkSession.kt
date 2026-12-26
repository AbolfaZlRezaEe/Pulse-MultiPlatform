package org.abolestan.pulsios.link

internal class LinkSession(
    val channel: SecureChannel,
    val pairingKey: ByteArray,
    val code: String = "",
)
