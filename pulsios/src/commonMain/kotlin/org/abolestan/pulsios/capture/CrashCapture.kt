package org.abolestan.pulsios.capture

internal expect fun installCrashCapture(onCrash: (Throwable) -> Unit)
