package org.abolestan.pulsios.benchmark

import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.capture.TaskCompletion
import org.abolestan.pulsios.capture.LogRecord
import org.abolestan.pulsios.model.LogLevel
import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.ResponseRecord
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.store.InspectorStore
import java.io.File
import java.nio.file.Files

internal class BenchmarkFixture(
    private val sessionId: String = "benchmark",
    val directory: File = Files.createTempDirectory("inspector_benchmark").toFile(),
) {
    val platform = DesktopInspectorPlatform(directory)
    val store = InspectorStore(
        fileSystem = FileSystem.SYSTEM,
        rootDirectory = directory.toOkioPath(),
        sessionLock = platform.sessionLock,
        session = platform.session(sessionId, System.currentTimeMillis()),
        dispatcher = Dispatchers.IO.limitedParallelism(1),
    )
    val recorder = NetworkRecorder(store)

    fun fill(count: Int) {
        repeat(count) { index ->
            val request = RequestRecord(
                url = "https://api.example.com/api/conversations/$index/messages?page=$index&token=secret",
                method = if (index % 3 == 0) "POST" else "GET",
                headers = mapOf(
                    "Accept" to "application/json",
                    "Authorization" to "Bearer secret",
                    "User-Agent" to "Sample/1.0",
                ),
            )
            val id = recorder.start(request)
            recorder.complete(
                id,
                TaskCompletion(
                    response = ResponseRecord(
                        statusCode = if (index % 10 == 0) 500 else 200,
                        headers = mapOf("Content-Type" to "application/json"),
                    ),
                    currentRequest = request,
                    responseBody = json(1_000),
                ),
            )
            if (index % 2 == 0) {
                recorder.log(
                    LogRecord(
                        level = LogLevel.DEBUG,
                        label = "Under-Develop",
                        text = "Request $index was successful",
                    ),
                )
            }
        }
    }

    fun json(size: Int): ByteArray {
        val item = """{"id":1,"title":"A conversation about contracts","token":"secret","pinned":false,"tags":["a","b"],"owner":{"id":7,"name":"Alex","url":"https://example.com/u/7"}}"""
        return List((size / item.length).coerceAtLeast(1)) { item }
            .joinToString(",", """{"data":[""", "]}")
            .encodeToByteArray()
    }

    fun delete() {
        store.close()
        directory.deleteRecursively()
    }
}
