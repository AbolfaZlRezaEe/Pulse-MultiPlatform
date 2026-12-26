package org.abolestan.pulsios

import okhttp3.EventListener
import okhttp3.Interceptor
import okhttp3.OkHttpClient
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
 * It replaces the client's `eventListenerFactory`, so an event listener set before this call no longer gets events.
 *
 * ```kotlin
 * val client = OkHttpClient.Builder()
 *     .addPulsios()
 *     .build()
 * ```
 *
 * @return the same builder.
 */
fun OkHttpClient.Builder.addPulsios(): OkHttpClient.Builder {
    val interceptor = pulsiosInterceptor()
    (interceptor as? EventListener.Factory)?.let(::eventListenerFactory)
    return addInterceptor(interceptor)
}
