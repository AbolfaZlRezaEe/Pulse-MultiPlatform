package org.abolestan.pulsios.compression

internal fun ByteArray.shortLe(offset: Int): Int =
    (this[offset].toInt() and 0xff) or ((this[offset + 1].toInt() and 0xff) shl 8)

internal fun ByteArray.intLe(offset: Int): Int = shortLe(offset) or (shortLe(offset + 2) shl 16)

internal fun ByteArray.longLe(offset: Int): Long =
    (intLe(offset).toLong() and 0xffffffffL) or (intLe(offset + 4).toLong() shl 32)
