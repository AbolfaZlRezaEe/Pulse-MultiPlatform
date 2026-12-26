package org.abolestan.pulse.capture

expect fun installCrashCapture(onCrash: (Throwable) -> Unit)
