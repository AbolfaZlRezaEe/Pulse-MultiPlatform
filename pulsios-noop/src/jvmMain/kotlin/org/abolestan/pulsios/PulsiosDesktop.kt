package org.abolestan.pulsios

import java.io.File

/** Desktop settings. They are not used in `pulsios-noop`. */
object PulsiosDesktop {
    private const val DEFAULT_APPLICATION_NAME = "Pulsios"

    var applicationName: String = DEFAULT_APPLICATION_NAME
    var directory: File? = null
}
