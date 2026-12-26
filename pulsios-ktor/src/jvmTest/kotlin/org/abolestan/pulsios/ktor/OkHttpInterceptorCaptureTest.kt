package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okhttp3.OkHttpClient
import org.abolestan.pulsios.addPulsios

class OkHttpInterceptorCaptureTest : EngineCaptureTest() {
    override val recordsConnection: Boolean = true

    override fun client(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp) {
        engine { preconfigured = OkHttpClient.Builder().addPulsios().build() }
        configure()
    }
}
