package org.abolestan.pulsios.capture

import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalNativeApi::class)
internal actual fun installCrashCapture(onCrash: (Throwable) -> Unit) {
    var previous: ReportUnhandledExceptionHook? = null
    previous = setUnhandledExceptionHook { throwable ->
        runCatching { onCrash(throwable) }
        previous?.invoke(throwable)
    }
}
