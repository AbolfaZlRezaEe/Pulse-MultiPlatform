package org.abolestan.pulse.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp

class OkHttpEngineCaptureTest : EngineCaptureTest() {
    override fun client(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp, configure)
}
