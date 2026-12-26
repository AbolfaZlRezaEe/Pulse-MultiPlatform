package org.abolestan.pulsios

import java.io.File

object PulsiosDesktop {
    private const val DEFAULT_APPLICATION_NAME = "Pulsios"

    var applicationName: String = DEFAULT_APPLICATION_NAME
    var directory: File? = null
}
