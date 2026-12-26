package org.abolestan.pulsios.platform

import androidx.compose.ui.graphics.ImageBitmap
import okio.FileSystem
import okio.Path
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.remote.RemoteTransport
import org.abolestan.pulsios.store.SessionLock

/** The platform services that the inspector needs. */
internal interface InspectorPlatform {
    val fileSystem: FileSystem
    /** Where sessions and settings are stored. */
    val rootDirectory: Path
    val workDirectory: Path
        get() = rootDirectory / "temporary"
    val sessionLock: SessionLock
    val remoteTransport: RemoteTransport

    fun session(
        id: String,
        createdAt: Long,
    ): SessionRecord

    fun shareFile(
        name: String,
        data: ByteArray,
        mimeType: String,
    )

    fun copyText(text: String)

    fun openInBrowser(html: ByteArray)

    fun renderPdf(content: StyledContent): ByteArray

    fun pdfPages(data: ByteArray): List<ImageBitmap>

    fun removeLeftovers()
}
