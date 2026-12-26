package org.abolestan.pulsios

import java.io.File

class PulsiosViewer(
    directory: File? = null,
    name: String? = null,
) : AutoCloseable {
    fun start() = Unit

    fun open(file: File) = Unit

    override fun close() = Unit
}
