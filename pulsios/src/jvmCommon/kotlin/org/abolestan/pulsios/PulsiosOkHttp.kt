package org.abolestan.pulsios

import okhttp3.EventListener
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import org.abolestan.pulsios.capture.OkHttpRecorder

private val okHttpRecorder by lazy { OkHttpRecorder { if (Pulsios.ensureStarted()) Pulsios.recorder else null } }

fun pulsiosInterceptor(): Interceptor {
    Pulsios.start()
    return okHttpRecorder
}

fun OkHttpClient.Builder.addPulsios(): OkHttpClient.Builder {
    val interceptor = pulsiosInterceptor()
    (interceptor as? EventListener.Factory)?.let(::eventListenerFactory)
    return addInterceptor(interceptor)
}
