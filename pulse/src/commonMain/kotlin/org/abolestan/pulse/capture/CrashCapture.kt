package org.abolestan.pulse.capture

internal expect fun installCrashCapture(onCrash: (Throwable) -> Unit)
