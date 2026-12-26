package org.abolestan.pulsios.link

import dev.whyoleg.cryptography.BinarySize.Companion.bytes
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.DelicateCryptographyApi
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.EC
import dev.whyoleg.cryptography.algorithms.ECDH
import dev.whyoleg.cryptography.algorithms.HKDF
import dev.whyoleg.cryptography.algorithms.HMAC
import dev.whyoleg.cryptography.algorithms.SHA256
import dev.whyoleg.cryptography.operations.IvAuthenticatedCipher
import dev.whyoleg.cryptography.random.CryptographyRandom
import okio.Buffer

@OptIn(DelicateCryptographyApi::class)
internal object LinkCrypto {
    private const val KEY_SIZE = 32
    private const val NONCE_SIZE = 32
    private const val CODE_RANGE = 1_000_000
    private const val CODE_LENGTH = 6
    private const val IV_PADDING = 4

    private val provider = CryptographyProvider.Default

    fun nonce(): ByteArray = CryptographyRandom.nextBytes(NONCE_SIZE)

    suspend fun keyPair(): LinkKeyPair {
        val pair = provider.get(ECDH).keyPairGenerator(EC.Curve.P256).generateKey()
        return LinkKeyPair(
            publicKey = pair.publicKey.encodeToByteArray(EC.PublicKey.Format.RAW),
            privateKey = pair.privateKey,
        )
    }

    suspend fun sharedSecret(
        own: LinkKeyPair,
        otherPublicKey: ByteArray,
    ): ByteArray {
        val other = provider.get(ECDH)
            .publicKeyDecoder(EC.Curve.P256)
            .decodeFromByteArray(EC.PublicKey.Format.RAW, otherPublicKey)
        return own.privateKey.sharedSecretGenerator().generateSharedSecretToByteArray(other)
    }

    suspend fun hash(vararg parts: ByteArray): ByteArray {
        val input = Buffer()
        parts.forEach { input.writeInt(it.size).write(it) }
        return provider.get(SHA256).hasher().hash(input.readByteArray())
    }

    suspend fun commitment(
        publicKey: ByteArray,
        nonce: ByteArray,
    ): ByteArray = hash("pulsios commitment".encodeToByteArray(), publicKey, nonce)

    suspend fun code(transcript: ByteArray): String {
        val digest = hash("pulsios code".encodeToByteArray(), transcript)
        val value = Buffer().write(digest).readLong().toULong() % CODE_RANGE.toULong()
        return value.toString().padStart(CODE_LENGTH, '0')
    }

    suspend fun derive(
        secret: ByteArray,
        salt: ByteArray,
        purpose: String,
    ): ByteArray = provider.get(HKDF)
        .secretDerivation(
            digest = SHA256,
            outputSize = KEY_SIZE.bytes,
            salt = salt,
            info = "pulsios $purpose".encodeToByteArray(),
        )
        .deriveSecretToByteArray(secret)

    suspend fun proof(
        key: ByteArray,
        role: String,
        transcript: ByteArray,
    ): ByteArray = provider.get(HMAC)
        .keyDecoder(SHA256)
        .decodeFromByteArray(HMAC.Key.Format.RAW, key)
        .signatureGenerator()
        .generateSignature(role.encodeToByteArray() + transcript)

    fun matches(
        first: ByteArray,
        second: ByteArray,
    ): Boolean {
        if (first.size != second.size) return false
        var difference = 0
        first.indices.forEach { difference = difference or (first[it].toInt() xor second[it].toInt()) }
        return difference == 0
    }

    suspend fun cipher(key: ByteArray): IvAuthenticatedCipher = provider.get(AES.GCM)
        .keyDecoder()
        .decodeFromByteArray(AES.Key.Format.RAW, key)
        .cipher()

    fun iv(counter: Long): ByteArray = Buffer()
        .write(ByteArray(IV_PADDING))
        .writeLong(counter)
        .readByteArray()
}
