package org.abolestan.pulsios.link

import dev.whyoleg.cryptography.algorithms.ECDH

internal class LinkKeyPair(
    val publicKey: ByteArray,
    val privateKey: ECDH.PrivateKey,
)
