package org.abolestan.pulsios.ktor

import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class PluginStartTest {
    private companion object {
        const val TIMEOUT_SECONDS = 60L
    }

    @Test
    fun `installing the plugin outcome should start the inspector`() {
        val directory = Files.createTempDirectory("pulsios_plugin").toFile()
        val process = ProcessBuilder(
            File(System.getProperty("java.home"), "bin/java").path,
            "-Djava.awt.headless=true",
            "-cp",
            System.getProperty("java.class.path"),
            PluginStartProbe::class.java.name,
            directory.path,
        ).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        val output = process.inputStream.bufferedReader().readText().trim()
        process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        directory.deleteRecursively()
        assertEquals(0, process.exitValue())
        assertEquals("false true", output.lines().last())
    }
}
