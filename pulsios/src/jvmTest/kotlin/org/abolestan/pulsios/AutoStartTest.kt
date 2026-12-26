package org.abolestan.pulsios

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class AutoStartTest {
    private companion object {
        const val TIMEOUT_SECONDS = 60L
    }

    private fun probe(entry: String): String {
        val directory = Files.createTempDirectory("pulsios_probe").toFile()
        val process = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path,
            "-Djava.awt.headless=true",
            "-cp",
            System.getProperty("java.class.path"),
            AutoStartProbe::class.java.name,
            entry,
            directory.path,
        ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        val output = process.inputStream.bufferedReader().readText().trim()
        process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        directory.deleteRecursively()
        assertEquals(0, process.exitValue())
        return output.lines().last()
    }

    @Test
    fun `every recording entry point outcome should start the inspector`() {
        listOf(
            AutoStartProbe.ADD_PULSIOS,
            AutoStartProbe.INTERCEPTOR,
            AutoStartProbe.LOG,
            AutoStartProbe.DECODING_FAILURE,
            AutoStartProbe.SOCKET_IO,
            AutoStartProbe.MQTT,
        ).forEach { assertEquals("false true", probe(it), it) }
    }

    @Test
    fun `concurrent first use outcome should start once without failing`() {
        assertEquals("false true", probe(AutoStartProbe.CONCURRENT))
    }

    @Test
    fun `changing settings outcome should not start the inspector`() {
        assertEquals("false false", probe(AutoStartProbe.SETTINGS))
    }
}
