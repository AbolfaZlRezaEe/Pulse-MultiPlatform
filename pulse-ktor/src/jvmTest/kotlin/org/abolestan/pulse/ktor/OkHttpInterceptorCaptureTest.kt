package org.abolestan.pulse.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.OkHttpClient
import org.abolestan.pulse.addPulse

class OkHttpInterceptorCaptureTest : EngineCaptureTest() {
    override val recordsConnection: Boolean = true

    override val storesDecodedBodies: Boolean = false

    override fun client(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp) {
        engine { preconfigured = OkHttpClient.Builder().addPulse().build() }
        configure()
    }
}
