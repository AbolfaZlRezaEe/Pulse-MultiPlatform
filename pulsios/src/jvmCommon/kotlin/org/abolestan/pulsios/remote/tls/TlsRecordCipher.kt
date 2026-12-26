package org.abolestan.pulsios.remote.tls

import java.nio.ByteBuffer
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

internal class TlsRecordCipher(
    key: ByteArray,
    private val salt: ByteArray,
) {
    private companion object {
        const val ALGORITHM = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
        const val TAG_SIZE = 16
        const val NONCE_SIZE = 8
        const val HEADER_SIZE = 13
    }

    private val key = SecretKeySpec(key, "AES")
    private var sequence = 0L

    fun seal(
        type: Int,
        version: Int,
        plain: ByteArray,
    ): ByteArray {
        val nonce = ByteBuffer.allocate(NONCE_SIZE).putLong(sequence).array()
        val cipher = cipher(Cipher.ENCRYPT_MODE, nonce)
        cipher.updateAAD(header(type, version, plain.size))
        return nonce + cipher.doFinal(plain)
    }

    fun open(
        type: Int,
        version: Int,
        body: ByteArray,
    ): ByteArray {
        require(body.size >= NONCE_SIZE + TAG_SIZE) { "TLS record is too small" }
        val cipher = cipher(Cipher.DECRYPT_MODE, body.copyOf(NONCE_SIZE))
        cipher.updateAAD(header(type, version, body.size - NONCE_SIZE - TAG_SIZE))
        return cipher.doFinal(body, NONCE_SIZE, body.size - NONCE_SIZE)
    }

    private fun cipher(
        mode: Int,
        nonce: ByteArray,
    ): Cipher = Cipher.getInstance(ALGORITHM).apply { init(mode, key, GCMParameterSpec(TAG_BITS, salt + nonce)) }

    private fun header(
        type: Int,
        version: Int,
        size: Int,
    ): ByteArray = ByteBuffer.allocate(HEADER_SIZE)
        .putLong(sequence++)
        .put(type.toByte())
        .putShort(version.toShort())
        .putShort(size.toShort())
        .array()
}
