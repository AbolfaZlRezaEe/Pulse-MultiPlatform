package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin

class DarwinCaptureTest : EngineCaptureTest() {
    override fun client(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(Darwin, configure)
}
