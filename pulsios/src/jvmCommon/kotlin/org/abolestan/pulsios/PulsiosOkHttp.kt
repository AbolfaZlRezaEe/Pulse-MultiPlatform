package org.abolestan.pulsios

import okhttp3.EventListener
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import org.abolestan.pulsios.capture.ChainedEventListenerFactory
import org.abolestan.pulsios.capture.OkHttpRecorder

private val okHttpRecorder by lazy { OkHttpRecorder { if (Pulsios.ensureStarted()) Pulsios.recorder else null } }

/**
 * An application interceptor that records OkHttp requests, responses, bodies, errors and WebSocket frames.
 * It starts Pulsios. If Pulsios cannot start, requests pass through unrecorded.
 *
 * Added with `addInterceptor` alone it records no timing or connection details; use [addPulsios] to get them.
 *
 * ```kotlin
 * OkHttpClient.Builder().addInterceptor(pulsiosInterceptor())
 * ```
 *
 * In `pulsios-noop` it only calls `proceed`.
 */
fun pulsiosInterceptor(): Interceptor {
    Pulsios.start()
    return okHttpRecorder
}

/**
 * Records the calls of this client: the interceptor of [pulsiosInterceptor] plus an event listener for DNS, connect and
 * TLS timing and connection details. Bodies are passed through while they are recorded; a body over 8 MB is not stored.
 *
 * An event listener or `eventListenerFactory` set on the builder before this call keeps getting every event. One set
 * after this call replaces the one of Pulsios and cannot be intercepted, so set yours first; otherwise there are no
 * timing and connection details. Calling it again records nothing twice.
 *
 * It builds the client once to read the listener that is set.
 *
 * ```kotlin
 * val client = OkHttpClient.Builder()
 *     .eventListener(myEventListener)
 *     .addPulsios()
 *     .build()
 * ```
 *
 * @return the same builder.
 */
fun OkHttpClient.Builder.addPulsios(): OkHttpClient.Builder {
    val interceptor = pulsiosInterceptor()
    val host = build().eventListenerFactory
    if (host !== interceptor && host !is ChainedEventListenerFactory) {
        eventListenerFactory(ChainedEventListenerFactory(host, okHttpRecorder))
    }
    if (interceptor !in interceptors()) addInterceptor(interceptor)
    return this
}
