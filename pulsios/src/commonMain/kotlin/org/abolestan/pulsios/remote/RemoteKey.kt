package org.abolestan.pulsios.remote

import okio.ByteString.Companion.decodeHex
import okio.ByteString.Companion.encodeUtf8

internal object RemoteKey {
    private const val PROTOCOL = "PulseLoggerProtocol"
    private const val BYTE_ORDER_MARK = '\uFEFF'

    val identity: ByteArray = (BYTE_ORDER_MARK + PROTOCOL)
        .flatMap { listOf(it.code.toByte(), (it.code shr Byte.SIZE_BITS).toByte()) }
        .toByteArray()

    fun derive(passcode: String): String = PROTOCOL.encodeUtf8().hmacSha256(passcode.encodeUtf8()).hex()

    fun bytes(key: String): ByteArray = key.decodeHex().toByteArray()
}
