package org.abolestan.pulse

import okhttp3.Interceptor
import okhttp3.OkHttpClient

fun pulseInterceptor(): Interceptor = Interceptor { it.proceed(it.request()) }

fun OkHttpClient.Builder.addPulse(): OkHttpClient.Builder = this
