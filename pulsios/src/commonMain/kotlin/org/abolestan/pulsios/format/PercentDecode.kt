package org.abolestan.pulsios.format

internal fun percentDecode(value: String): String {
    if ('%' !in value && '+' !in value) return value
    val output = ByteArray(value.length * 4)
    var size = 0
    var index = 0
    while (index < value.length) {
        val character = value[index]
        val hex = if (character == '%' && index + 2 < value.length) {
            value.substring(index + 1, index + 3).toIntOrNull(16)
        } else {
            null
        }
        if (hex != null) {
            output[size++] = hex.toByte()
            index += 3
        } else {
            val end = if (character.isHighSurrogate() && index + 1 < value.length) index + 2 else index + 1
            val bytes = if (character == '+') byteArrayOf(' '.code.toByte()) else value.substring(index, end).encodeToByteArray()
            bytes.copyInto(output, size)
            size += bytes.size
            index = end
        }
    }
    return output.decodeToString(0, size)
}
