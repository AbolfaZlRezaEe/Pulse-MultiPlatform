package org.abolestan.pulse

import java.io.File

object PulseDesktop {
    private const val DEFAULT_APPLICATION_NAME = "Pulse"

    var applicationName: String = DEFAULT_APPLICATION_NAME
    var directory: File? = null
}
