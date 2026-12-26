package org.abolestan.pulse

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.abolestan.pulse.model.LogLevel
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntryPointTest {
    private companion object {
        const val LABEL = "Auth"
        const val SECRET = "s3cr3t"
        const val SCREEN = "login"
        const val FILE_NAME = "EntryPointTest.kt"
        val DIRECTORY: File = Files.createTempDirectory("pulse_entry").toFile()

        init {
            PulseDesktop.directory = DIRECTORY
        }
    }

    @Test
    fun `error log outcome should keep the caller file and hide secret metadata`() {
        Pulse.log(
            level = LogLevel.ERROR,
            label = LABEL,
            message = "refresh failed",
            metadata = mapOf("token" to SECRET, "screen" to SCREEN),
        )

        val message = runBlocking {
            Pulse.store.awaitIdle()
            Pulse.store.snapshot.value.messages.single { it.label == LABEL }
        }

        assertEquals(LogLevel.ERROR, message.level)
        assertEquals("refresh failed", message.text)
        assertEquals(FILE_NAME, message.file)
        assertEquals(SCREEN, message.metadata["screen"])
        assertFalse(SECRET in message.metadata.values)
    }

    @Test
    fun `decoding failure and mqtt before start outcome should record no tasks`() {
        Pulse.reportDecodingFailure(
            method = "GET",
            url = "https://example.com/api",
            cause = IllegalStateException("Illegal input"),
        )
        Pulse.recordMqtt("mqtt://example.com").connecting("client")

        runBlocking { Pulse.store.awaitIdle() }

        assertTrue(Pulse.store.snapshot.value.tasks.isEmpty())
    }

    @Test
    fun `call before start outcome should pass through without a record`() {
        val client = OkHttpClient.Builder()
            .addPulse()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("done".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val body = client.newCall(Request.Builder().url("https://example.com/api").build())
            .execute()
            .use { it.body.string() }

        runBlocking { Pulse.store.awaitIdle() }

        assertEquals("done", body)
        assertTrue(Pulse.store.snapshot.value.tasks.isEmpty())
    }
}
