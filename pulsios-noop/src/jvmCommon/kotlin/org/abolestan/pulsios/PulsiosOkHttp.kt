package org.abolestan.pulsios

import okhttp3.Interceptor
import okhttp3.OkHttpClient

fun pulsiosInterceptor(): Interceptor = Interceptor { it.proceed(it.request()) }

fun OkHttpClient.Builder.addPulsios(): OkHttpClient.Builder = this
