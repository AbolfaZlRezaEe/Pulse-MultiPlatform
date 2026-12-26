package org.abolestan.pulsios.ktor

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PluginStartTest {
    private companion object {
        const val TIMEOUT_SECONDS = 60L
    }

    @Test
    fun `installing the plugin outcome should start the inspector`() {
        val directory = Files.createTempDirectory("pulsios_plugin").toFile()
        val output = File(directory, "output.txt")
        val process = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path,
            "-Djava.awt.headless=true",
            "-cp",
            System.getProperty("java.class.path"),
            PluginStartProbe::class.java.name,
            directory.path,
        ).redirectOutput(output).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        val isExited = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!isExited) process.destroyForcibly().waitFor()
        val text = output.readText().trim()
        directory.deleteRecursively()
        assertTrue(isExited)
        assertEquals(0, process.exitValue())
        assertEquals("false true", text.lines().last())
    }
}
