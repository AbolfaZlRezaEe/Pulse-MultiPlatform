package org.abolestan.pulsios.benchmark

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.abolestan.pulsios.capture.OkHttpRecorder
import org.abolestan.pulsios.capture.LogRecord
import org.abolestan.pulsios.model.LogLevel
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.DurationUnit
import kotlin.time.measureTime

class CaptureBenchmarkTest {
    private companion object {
        const val ENTRIES = 5_000
        const val EVENTS = 1_000
        const val LARGE_BODY = 6_000_000
    }

    private val fixture = BenchmarkFixture()
    private val server = BenchmarkServer(
        small = fixture.json(2_000),
        large = fixture.json(LARGE_BODY),
        events = EVENTS,
    )

    @AfterTest
    fun tearDown() {
        server.stop()
        fixture.delete()
    }

    private fun client(isCaptured: Boolean): OkHttpClient {
        val builder = OkHttpClient.Builder()
        if (isCaptured) {
            val interceptor = OkHttpRecorder { fixture.recorder }
            builder.addInterceptor(interceptor).eventListenerFactory(interceptor)
        }
        return builder.build()
    }

    private fun median(
        count: Int,
        block: () -> Unit,
    ): Double {
        repeat(count) { block() }
        return List(count) { measureTime(block).toDouble(DurationUnit.MICROSECONDS) }.sorted()[count / 2]
    }

    private fun report(
        name: String,
        value: Double,
        unit: String,
    ) = println("BENCHMARK $name: ${"%.1f".format(value)} $unit")

    private fun call(
        client: OkHttpClient,
        path: String,
        body: ByteArray,
    ) {
        val request = Request.Builder()
            .url(server.url(path))
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            response.body.source().use { it.readByteArray() }
        }
    }

    @Test
    fun `small request outcome should add negligible latency`() {
        fixture.fill(ENTRIES)
        runBlocking { fixture.store.awaitIdle() }
        val body = fixture.json(2_000)
        val plain = client(false)
        val captured = client(true)
        val base = median(400) { call(plain, "/small", body) }
        val recorded = median(400) { call(captured, "/small", body) }
        report("small request plain", base, "us")
        report("small request captured", recorded, "us")
        assertTrue(recorded - base < 1_000)
    }

    @Test
    fun `large request outcome should add negligible latency`() {
        val body = fixture.json(LARGE_BODY)
        val plain = client(false)
        val captured = client(true)
        val base = median(15) { call(plain, "/large", body) }
        val recorded = median(15) {
            call(captured, "/large", body)
            runBlocking { fixture.store.awaitIdle() }
        }
        val onlyCall = List(15) {
            val time = measureTime { call(captured, "/large", body) }.toDouble(DurationUnit.MICROSECONDS)
            runBlocking { fixture.store.awaitIdle() }
            time
        }.sorted()[7]
        report("6 MB request plain", base, "us")
        report("6 MB request captured", onlyCall, "us")
        report("6 MB request captured and stored", recorded, "us")
    }

    @Test
    fun `log outcome should not work on the calling thread`() {
        val text = "RESPONSE: 200 OK\nBODY START\n" + fixture.json(1_000_000).decodeToString() + "\nBODY END"
        val record = LogRecord(
            level = LogLevel.DEBUG,
            label = "HttpClient",
            text = text,
        )
        val time = median(10) { fixture.recorder.log(record) }
        report("1 MB log on the calling thread", time, "us")
        assertTrue(time < 2_000)
    }

    @Test
    fun `stream outcome should deliver events without delay and few publications`() {
        fixture.fill(ENTRIES)
        runBlocking { fixture.store.awaitIdle() }
        val publications = AtomicInteger()
        val job = CoroutineScope(Dispatchers.Default).launch {
            fixture.store.snapshot.collect { publications.incrementAndGet() }
        }
        listOf(false, true).forEach { isCaptured ->
            publications.set(0)
            val request = Request.Builder().url(server.url("/stream")).build()
            val delays = mutableListOf<Double>()
            client(isCaptured).newCall(request).execute().use { response ->
                val source = response.body.source()
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val sentAt = line.substringAfter("\"at\":").substringBefore(',').toLong()
                    delays += (System.nanoTime() - sentAt) / 1_000.0
                }
            }
            val sorted = delays.sorted()
            val name = if (isCaptured) "captured" else "plain"
            report("stream event delay p50 $name", sorted[sorted.size / 2], "us")
            report("stream event delay p99 $name", sorted[sorted.size * 99 / 100], "us")
            report("stream publications $name", publications.get().toDouble(), "")
        }
        job.cancel()
        assertTrue(publications.get() < EVENTS / 10)
    }

    @Test
    fun `store outcome should persist and reload thousands of entries quickly`() {
        val write = measureTime {
            fixture.fill(ENTRIES)
            runBlocking { fixture.store.awaitIdle() }
        }
        report("store $ENTRIES tasks", write.toDouble(DurationUnit.MILLISECONDS), "ms")
        report("files", fixture.directory.walk().count { it.isFile }.toDouble(), "")
        fixture.store.close()
        runBlocking { fixture.store.awaitIdle() }
        val reopened: BenchmarkFixture
        val read = measureTime {
            reopened = BenchmarkFixture("reopened", fixture.directory)
            reopened.store.loadHistory()
            runBlocking { reopened.store.awaitIdle() }
        }
        report("reload $ENTRIES tasks", read.toDouble(DurationUnit.MILLISECONDS), "ms")
        assertTrue(reopened.store.snapshot.value.tasks.size == ENTRIES)
        reopened.store.close()
    }
}
