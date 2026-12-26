package org.abolestan.pulsios

import java.io.File

/** A viewer that does nothing: no server is started and no file is opened. */
class PulsiosViewer(
    directory: File? = null,
    name: String? = null,
) : AutoCloseable {
    fun start() = Unit

    fun open(file: File) = Unit

    override fun close() = Unit
}
