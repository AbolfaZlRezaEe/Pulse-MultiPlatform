package org.abolestan.pulsios

import org.abolestan.pulsios.compression.LzfseDecoder
import org.abolestan.pulsios.compression.LzfseEncoder
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class LzfseTest {
    private companion object {
        const val COMPRESSION_TOOL = "/usr/bin/compression_tool"
        const val COMPRESSED_BY_APPLE = "YnZ4btgEAAA3AAAA4A97Im5hbWUiOiJ2YWx1ZSIsImxpc3QiOlsxLDIsM119OB/w//D/8P/w//Bi4X0GAAAAAAAAAGJ2eCQ="
    }

    private fun decode(data: ByteArray): ByteArray = LzfseDecoder().decode(data)

    @Test
    fun `apple compressed text outcome should be restored`() {
        val text = decode(Base64.getDecoder().decode(COMPRESSED_BY_APPLE)).decodeToString()

        assertEquals("""{"name":"value","list":[1,2,3]}""".repeat(40), text)
    }

    @Test
    fun `encoded data outcome should be restored`() {
        val data = Random(1).nextBytes(100_000)

        assertContentEquals(data, decode(LzfseEncoder().encode(data)))
        assertContentEquals(ByteArray(0), decode(LzfseEncoder().encode(ByteArray(0))))
    }

    @Test
    fun `apple tool outcome should be compatible both ways`() {
        if (!File(COMPRESSION_TOOL).canExecute()) return
        val random = Random(7)
        val words = List(300) { index -> "word$index-${random.nextInt()}" }
        listOf(1, 40, 3_000, 70_000, 900_000).forEach { size ->
            val data = generateSequence { words[random.nextInt(words.size)] }
                .take(size / 10 + 1)
                .joinToString(" ")
                .take(size)
                .encodeToByteArray()

            assertContentEquals(data, decode(tool("-encode", data)), "decoding $size bytes")
            assertContentEquals(data, tool("-decode", LzfseEncoder().encode(data)), "encoding $size bytes")
        }
    }

    private fun tool(
        mode: String,
        data: ByteArray,
    ): ByteArray {
        val input = Files.createTempFile("lzfse", ".in").toFile()
        val output = Files.createTempFile("lzfse", ".out").toFile()
        return try {
            input.writeBytes(data)
            val process = ProcessBuilder(COMPRESSION_TOOL, mode, "-a", "lzfse", "-i", input.path, "-o", output.path)
                .redirectErrorStream(true)
                .start()
            process.inputStream.readBytes()
            assertEquals(0, process.waitFor())
            output.readBytes()
        } finally {
            input.delete()
            output.delete()
        }
    }
}
