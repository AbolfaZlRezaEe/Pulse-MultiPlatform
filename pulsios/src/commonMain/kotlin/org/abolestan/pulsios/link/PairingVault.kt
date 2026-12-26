package org.abolestan.pulsios.link

internal interface PairingVault {
    fun read(): ByteArray?

    fun write(data: ByteArray)
}
