package org.abolestan.pulsios

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.capture.LogRecord
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.model.CodingKeyRecord
import org.abolestan.pulsios.model.DecodingErrorKind
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.LogMessageRecord
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.model.TaskState
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.store.InspectorStore
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LogPipeTest {
    private val directory: File = Files.createTempDirectory("inspector_logs").toFile()
    private val platform = DesktopInspectorPlatform(directory)
    private val store = InspectorStore(
        fileSystem = FileSystem.SYSTEM,
        rootDirectory = directory.toOkioPath(),
        sessionLock = platform.sessionLock,
        session = platform.session("logs", System.currentTimeMillis()),
        dispatcher = Dispatchers.IO.limitedParallelism(1),
    )
    private val recorder = NetworkRecorder(store)

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun log(
        text: String,
        label: String = "App",
        level: LogLevel = LogLevel.DEBUG,
        throwable: Throwable? = null,
        callSite: Throwable = Throwable(),
    ) = recorder.log(
        LogRecord(
            level = level,
            label = label,
            text = text,
            throwable = throwable,
            callSite = callSite,
        ),
    )

    private fun messages(): List<LogMessageRecord> = runBlocking {
        store.awaitIdle()
        store.snapshot.value.messages
    }

    @Test
    fun `log outcome should reach the inspector with its source`() {
        log("started", callSite = Throwable())
        log("broken", level = LogLevel.ERROR, callSite = Throwable())

        val (first, second) = messages()
        assertEquals("started", first.text)
        assertEquals("App", first.label)
        assertEquals(LogLevel.DEBUG, first.level)
        assertEquals("LogPipeTest.kt", first.file)
        assertContains(first.function, "LogPipeTest.log outcome")
        assertTrue(first.line > 0)
        assertEquals(LogLevel.ERROR, second.level)
        assertEquals("broken", second.text)
    }

    @Test
    fun `handled exception outcome should be stored with its stack trace`() {
        val exception = IllegalStateException("no session")
        log(exception.toString(), level = LogLevel.ERROR, throwable = exception)

        val message = messages().single()
        assertEquals(LogLevel.ERROR, message.level)
        assertContains(message.text, "IllegalStateException: no session")
        assertContains(message.text, "at org.abolestan.pulsios.LogPipeTest")
    }

    @Test
    fun `sensitive log outcome should be hidden`() {
        val secrets = listOf(
            "LoginRequest(phoneNumber=5550134567, otp=48213, code=48213)",
            "Authorization: Bearer abc.def-123",
            "got eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0In0.c2lnbmF0dXJl back",
            """{"accessToken":"s3cr3t","refreshToken":"s3cr3t"}""",
            "https://user:s3cr3t@example.com/a?accessToken=s3cr3t&page=2",
            "mail someone@example.com",
            "HttpException(code=500, isOtp=true, smartphone=x)",
        )

        secrets.forEach { log(it) }

        val texts = messages().map { it.text }
        val all = texts.joinToString("\n")
        listOf("5550", "48213", "abc.def", "eyJ", "s3cr3t", "example.com").forEach { assertFalse(it in all, "$it in $all") }
        assertContains(all, "page=2")
        assertEquals(secrets.last(), texts.last())
    }

    @Test
    fun `decoding failure outcome should mark the latest matching request`() = runBlocking {
        val id = recorder.start(RequestRecord(url = "https://example.com/api?token=a", method = "GET"))
        recorder.decodingFailed(
            method = "GET",
            url = "https://example.com/api?token=b",
            cause = IllegalStateException(
                "Illegal input",
                IllegalArgumentException(
                    "Unexpected JSON token at offset 9: Expected quotation mark '\"', but had '1' instead " +
                        "at path: $.data[2].name\nJSON input: {\"phone\":\"5550134567\"}",
                ),
            ),
        )
        recorder.complete(id, TaskCompletion(response = ResponseRecord(200)))
        store.awaitIdle()

        val task = store.snapshot.value.tasks.single()
        val error = assertNotNull(task.error?.decodingError)
        assertEquals(TaskState.FAILURE, task.state)
        assertEquals("Decoding Failed", task.error?.shortDescription)
        assertEquals(DecodingErrorKind.TYPE_MISMATCH, error.kind)
        assertEquals(
            listOf(
                CodingKeyRecord("data"),
                CodingKeyRecord("2", isIndex = true),
                CodingKeyRecord("name"),
            ),
            error.path,
        )
        assertFalse("5550" in task.error.toString())
    }
}
