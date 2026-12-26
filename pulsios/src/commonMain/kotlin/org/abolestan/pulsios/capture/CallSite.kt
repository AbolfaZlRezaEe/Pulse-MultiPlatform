package org.abolestan.pulsios.capture

internal const val INSPECTOR_CLASS = "org.abolestan.pulsios.Pulsios"

internal expect fun sourceLocation(callSite: Throwable): SourceLocation?
