package org.abolestan.pulsios.remote.tls

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

internal object TlsRandomFunction {
    private const val ALGORITHM = "HmacSHA256"

    fun expand(
        secret: ByteArray,
        label: String,
        seed: ByteArray,
        size: Int,
    ): ByteArray {
        val mac = Mac.getInstance(ALGORITHM).apply { init(SecretKeySpec(secret, ALGORITHM)) }
        val labeledSeed = label.encodeToByteArray() + seed
        var chain = labeledSeed
        var result = ByteArray(0)
        while (result.size < size) {
            chain = mac.doFinal(chain)
            result += mac.doFinal(chain + labeledSeed)
        }
        return result.copyOf(size)
    }
}
