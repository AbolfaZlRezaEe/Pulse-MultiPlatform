package org.abolestan.pulse

import okhttp3.EventListener
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import org.abolestan.pulse.capture.OkHttpRecorder

private val okHttpRecorder by lazy { OkHttpRecorder { if (Pulse.isStarted) Pulse.recorder else null } }

fun pulseInterceptor(): Interceptor = okHttpRecorder

fun OkHttpClient.Builder.addPulse(): OkHttpClient.Builder {
    val interceptor = pulseInterceptor()
    (interceptor as? EventListener.Factory)?.let(::eventListenerFactory)
    return addInterceptor(interceptor)
}
