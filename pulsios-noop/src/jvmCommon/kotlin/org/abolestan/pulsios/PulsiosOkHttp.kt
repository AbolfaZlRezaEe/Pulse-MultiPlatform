package org.abolestan.pulsios

import okhttp3.Interceptor
import okhttp3.OkHttpClient

/** An interceptor that only calls `proceed`. */
fun pulsiosInterceptor(): Interceptor = Interceptor { it.proceed(it.request()) }

/** Returns the builder unchanged. */
fun OkHttpClient.Builder.addPulsios(): OkHttpClient.Builder = this
