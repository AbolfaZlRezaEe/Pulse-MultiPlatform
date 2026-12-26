package org.abolestan.pulse.platform

import androidx.compose.ui.graphics.ImageBitmap
import okio.FileSystem
import okio.Path
import org.abolestan.pulse.format.StyledContent
import org.abolestan.pulse.model.SessionRecord
import org.abolestan.pulse.remote.RemoteTransport
import org.abolestan.pulse.store.SessionLock

interface InspectorPlatform {
    val fileSystem: FileSystem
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
