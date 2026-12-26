package org.abolestan.pulsios.platform

import android.annotation.SuppressLint
import android.content.Context

@SuppressLint("StaticFieldLeak")
object InspectorContext {
    lateinit var application: Context

    internal val isReady: Boolean
        get() = ::application.isInitialized
}
