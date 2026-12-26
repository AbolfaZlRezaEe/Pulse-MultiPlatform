package org.abolestan.pulsios.archive

import org.abolestan.pulsios.resources.Res

internal class ArchiveTemplates(
    val store: ByteArray,
    val archive: ByteArray,
) {
    companion object {
        private const val STORE_FILE = "files/pulse_store.sqlite"
        private const val ARCHIVE_FILE = "files/pulse_archive.sqlite"

        suspend fun load(): ArchiveTemplates = ArchiveTemplates(
            store = Res.readBytes(STORE_FILE),
            archive = Res.readBytes(ARCHIVE_FILE),
        )
    }
}
