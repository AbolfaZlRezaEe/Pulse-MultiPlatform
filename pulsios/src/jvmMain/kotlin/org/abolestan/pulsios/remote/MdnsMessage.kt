package org.abolestan.pulsios.remote

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.nio.ByteBuffer

internal class MdnsMessage private constructor(
    private val buffer: ByteBuffer,
) {
    companion object {
        private const val TYPE_A = 1
        private const val TYPE_PTR = 12
        private const val TYPE_TXT = 16
        private const val TYPE_SRV = 33
        private const val CLASS_INTERNET = 1
        private const val HEADER_SIZE = 12
        private const val POINTER_MASK = 0xC0
        private const val POINTER_LIMIT = 32
        private const val ADDRESS_SIZE = 4
        private const val PROTECTED_PREFIX = "protected="

        fun query(serviceType: String): ByteArray {
            val bytes = ByteArrayOutputStream()
            DataOutputStream(bytes).run {
                writeShort(0)
                writeShort(0)
                writeShort(1)
                writeShort(0)
                writeShort(0)
                writeShort(0)
                serviceType.split('.').filter { it.isNotEmpty() }.forEach {
                    val label = it.encodeToByteArray()
                    writeByte(label.size)
                    write(label)
                }
                writeByte(0)
                writeShort(TYPE_PTR)
                writeShort(CLASS_INTERNET)
            }
            return bytes.toByteArray()
        }

        fun servers(
            data: ByteArray,
            length: Int,
            serviceType: String,
            source: InetAddress,
        ): List<RemoteServer> = runCatching {
            MdnsMessage(ByteBuffer.wrap(data, 0, length)).read(serviceType, source)
        }.getOrDefault(emptyList())
    }

    private val instances = mutableListOf<String>()
    private val services = mutableMapOf<String, Pair<String, Int>>()
    private val protections = mutableMapOf<String, Boolean>()
    private val addresses = mutableMapOf<String, String>()

    private fun read(
        serviceType: String,
        source: InetAddress,
    ): List<RemoteServer> {
        buffer.position(HEADER_SIZE)
        val questions = buffer.getShort(4).toInt() and 0xFFFF
        val records = (6 until HEADER_SIZE step 2).sumOf { buffer.getShort(it).toInt() and 0xFFFF }
        repeat(questions) {
            name()
            buffer.position(buffer.position() + 4)
        }
        repeat(records) { record(serviceType.trimEnd('.')) }
        return instances.distinct().mapNotNull { instance ->
            val (target, port) = services[instance.lowercase()] ?: return@mapNotNull null
            RemoteServer(
                name = instance.dropLast(serviceType.trimEnd('.').length + 1),
                isProtected = protections[instance.lowercase()] == true,
                host = addresses[target.lowercase()] ?: source.hostAddress,
                port = port,
            )
        }
    }

    private fun record(serviceType: String) {
        val owner = name()
        val type = unsignedShort()
        buffer.position(buffer.position() + 2)
        val timeToLive = buffer.getInt()
        val size = unsignedShort()
        val end = buffer.position() + size
        when (type) {
            TYPE_PTR -> {
                val instance = name()
                if (timeToLive != 0 && owner.equals(serviceType, ignoreCase = true)) instances += instance
            }
            TYPE_SRV -> {
                buffer.position(buffer.position() + 4)
                val port = unsignedShort()
                services[owner.lowercase()] = name() to port
            }
            TYPE_TXT -> protections[owner.lowercase()] = texts(end).any {
                it.startsWith(PROTECTED_PREFIX) && it.removePrefix(PROTECTED_PREFIX).toBoolean()
            }
            TYPE_A -> if (size == ADDRESS_SIZE) {
                val address = ByteArray(ADDRESS_SIZE).also { buffer.get(it) }
                addresses[owner.lowercase()] = InetAddress.getByAddress(address).hostAddress
            }
        }
        buffer.position(end)
    }

    private fun texts(end: Int): List<String> {
        val texts = mutableListOf<String>()
        while (buffer.position() < end) {
            val bytes = ByteArray(buffer.get().toInt() and 0xFF).also { buffer.get(it) }
            texts += bytes.decodeToString()
        }
        return texts
    }

    private fun unsignedShort(): Int = buffer.getShort().toInt() and 0xFFFF

    private fun name(): String {
        val labels = mutableListOf<String>()
        var resume = -1
        var jumps = 0
        while (true) {
            val length = buffer.get().toInt() and 0xFF
            if (length == 0) break
            if (length and POINTER_MASK == POINTER_MASK) {
                check(++jumps <= POINTER_LIMIT)
                val offset = (length and POINTER_MASK.inv() shl 8) or (buffer.get().toInt() and 0xFF)
                if (resume < 0) resume = buffer.position()
                buffer.position(offset)
            } else {
                labels += ByteArray(length).also { buffer.get(it) }.decodeToString()
            }
        }
        if (resume >= 0) buffer.position(resume)
        return labels.joinToString(".")
    }
}
