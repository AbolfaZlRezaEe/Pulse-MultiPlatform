package org.abolestan.pulsios

import okhttp3.OkHttpClient
import org.abolestan.pulsios.model.LogLevel
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.concurrent.thread

object AutoStartProbe {
    const val ADD_PULSIOS = "addPulsios"
    const val INTERCEPTOR = "interceptor"
    const val LOG = "log"
    const val DECODING_FAILURE = "decodingFailure"
    const val SOCKET_IO = "socketIo"
    const val MQTT = "mqtt"
    const val CONCURRENT = "concurrent"
    const val SETTINGS = "settings"
    const val DISCOVERY = "discovery"
    private const val THREADS = 16
    private const val DISCOVERY_MILLIS = 3_000L
    private const val URL = "https://example.com/probe"

    @JvmStatic
    fun main(arguments: Array<String>) {
        PulsiosDesktop.directory = File(arguments[1])
        val before = Pulsios.isStarted
        when (arguments[0]) {
            ADD_PULSIOS -> OkHttpClient.Builder().addPulsios()
            INTERCEPTOR -> pulsiosInterceptor()
            LOG -> Pulsios.log(LogLevel.INFO, "probe", "probe")
            DECODING_FAILURE -> Pulsios.reportDecodingFailure("GET", URL, IllegalStateException("probe"))
            SOCKET_IO -> Pulsios.recordSocketIo(URL)
            MQTT -> Pulsios.recordMqtt(URL)
            CONCURRENT -> startFromThreads()
            DISCOVERY -> {
                Pulsios.start()
                Thread.sleep(DISCOVERY_MILLIS)
            }
            SETTINGS -> {
                Pulsios.ignoredCallSitePackages = emptySet()
                Pulsios.redactionRules = Pulsios.redactionRules
            }
        }
        println("$before ${Pulsios.isStarted}")
    }

    private fun startFromThreads() {
        val gate = CountDownLatch(1)
        val threads = List(THREADS) {
            thread {
                gate.await()
                Pulsios.log(LogLevel.INFO, "probe", "probe")
                check(Pulsios.isStarted)
            }
        }
        gate.countDown()
        threads.forEach { it.join() }
    }
}
