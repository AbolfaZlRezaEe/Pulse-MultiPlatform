package org.abolestan.pulsios

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.abolestan.pulsios.model.LogLevel
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EntryPointTest {
    private companion object {
        const val LABEL = "Auth"
        const val THROWABLE_LABEL = "Upload"
        const val SECRET = "s3cr3t"
        const val SCREEN = "login"
        const val FILE_NAME = "EntryPointTest.kt"
        const val URL = "https://example.com/entry"
        val DIRECTORY: File = Files.createTempDirectory("pulsios_entry").toFile()

        init {
            PulsiosDesktop.directory = DIRECTORY
        }
    }

    @Test
    fun `error log outcome should keep the caller file and hide secret metadata`() {
        Pulsios.log(
            level = LogLevel.ERROR,
            label = LABEL,
            message = "refresh failed",
            metadata = mapOf("token" to SECRET, "screen" to SCREEN),
        )

        val message = runBlocking {
            Pulsios.store.awaitIdle()
            Pulsios.store.snapshot.value.messages.single { it.label == LABEL }
        }

        assertEquals(LogLevel.ERROR, message.level)
        assertEquals("refresh failed", message.text)
        assertEquals(FILE_NAME, message.file)
        assertEquals(SCREEN, message.metadata["screen"])
        assertFalse(SECRET in message.metadata.values)
    }

    @Test
    fun `call with the interceptor outcome should be recorded without calling start`() {
        val client = OkHttpClient.Builder()
            .addPulsios()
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

        val body = client.newCall(Request.Builder().url(URL).build())
            .execute()
            .use { it.body.string() }

        runBlocking { Pulsios.store.awaitIdle() }

        assertEquals("done", body)
        assertTrue(Pulsios.isStarted)
        assertEquals(1, Pulsios.store.snapshot.value.tasks.count { it.url == URL })
    }

    @Test
    fun `error log with a throwable should keep the message before the stack trace`() {
        Pulsios.log(
            level = LogLevel.ERROR,
            label = THROWABLE_LABEL,
            message = "upload failed",
            throwable = IllegalStateException("no session"),
        )

        val message = runBlocking {
            Pulsios.store.awaitIdle()
            Pulsios.store.snapshot.value.messages.single { it.label == THROWABLE_LABEL }
        }

        assertTrue(message.text.startsWith("upload failed\njava.lang.IllegalStateException: no session"))
        assertContains(message.text, "at org.abolestan.pulsios.EntryPointTest")
    }
}
