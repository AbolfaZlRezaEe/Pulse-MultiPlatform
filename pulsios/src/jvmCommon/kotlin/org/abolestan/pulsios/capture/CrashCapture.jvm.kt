package org.abolestan.pulsios.capture

internal actual fun installCrashCapture(onCrash: (Throwable) -> Unit) {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        runCatching { onCrash(throwable) }
        previous?.uncaughtException(thread, throwable) ?: throwable.printStackTrace()
    }
}
