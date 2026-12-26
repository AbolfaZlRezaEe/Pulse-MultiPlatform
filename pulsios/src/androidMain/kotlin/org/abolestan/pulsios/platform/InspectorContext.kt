package org.abolestan.pulsios.platform

import android.annotation.SuppressLint
import android.content.Context

/** Holds the application `Context`. Set by `PulsiosInitProvider`; apps do not need it. */
@SuppressLint("StaticFieldLeak")
internal object InspectorContext {
    lateinit var application: Context

    internal val isReady: Boolean
        get() = ::application.isInitialized
}
