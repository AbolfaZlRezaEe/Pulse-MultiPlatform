package org.abolestan.pulse.capture

internal const val INSPECTOR_CLASS = "org.abolestan.pulse.Pulse"

internal expect fun sourceLocation(callSite: Throwable): SourceLocation?
