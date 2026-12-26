package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import org.abolestan.pulsios.capture.IosUrlSessionCapture

class DarwinSessionCaptureTest : EngineCaptureTest() {
    override val recordsConnection: Boolean = true

    override fun client(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(Darwin) {
        engine { configureSession { IosUrlSessionCapture.install(this) } }
        configure()
    }
}
