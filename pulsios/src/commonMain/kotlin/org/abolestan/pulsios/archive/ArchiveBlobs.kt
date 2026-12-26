package org.abolestan.pulsios.archive

import okio.ByteString.Companion.toByteString
import org.abolestan.pulsios.model.BodyRecord

internal class ArchiveBlobs(
    private val archive: PulseTable,
    private val inlineLimit: Int,
) {
    private class Blob(
        val key: ByteArray,
        val size: Int,
        val contentType: String?,
        val inlineData: ByteArray?,
        var linkCount: Int = 0,
    )

    private val blobs = LinkedHashMap<String, Blob>()
    val count: Int get() = blobs.size
    val size: Long get() = blobs.values.sumOf { it.size.toLong() }

    fun add(
        data: ByteArray?,
        body: BodyRecord?,
    ): Long? {
        if (data == null || data.isEmpty()) return null
        val hash = data.toByteString().sha1()
        val name = hash.hex()
        val blob = blobs.getOrPut(name) {
            val isInline = data.size <= inlineLimit
            if (!isInline) archive.insert(mapOf("ZKEY" to name, "ZDATA" to data))
            Blob(
                key = hash.toByteArray(),
                size = data.size,
                contentType = body?.contentType,
                inlineData = data.takeIf { isInline },
            )
        }
        blob.linkCount++
        return blobs.keys.indexOf(name) + 1L
    }

    fun store(table: PulseTable) = blobs.values.forEach {
        table.insert(
            mapOf(
                "ZDECOMPRESSEDSIZE" to it.size,
                "ZISUNCOMPRESSED" to true,
                "ZLINKCOUNT" to it.linkCount,
                "ZSIZE" to it.size,
                "ZRAWCONTENTTYPE" to it.contentType,
                "ZINLINEDATA" to it.inlineData,
                "ZKEY" to it.key,
            ),
        )
    }
}
