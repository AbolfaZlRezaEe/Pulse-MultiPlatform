package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.cio.CIO

class CioCaptureTest : EngineCaptureTest() {
    override fun client(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(CIO, configure)
}
