package org.abolestan.pulsios

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.abolestan.pulsios.link.DesktopPairingVault
import org.abolestan.pulsios.link.HostedViewer
import org.abolestan.pulsios.link.ViewerProtocol
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.platform.InspectorPlatform
import org.abolestan.pulsios.viewer.ViewerController
import org.abolestan.pulsios.viewer.ViewerDirectories
import org.abolestan.pulsios.viewer.ViewerFiles
import org.abolestan.pulsios.viewer.ViewerServer
import java.io.File

class PulsiosViewer(
    directory: File? = null,
    name: String? = null,
) : AutoCloseable {
    private val root = directory ?: ViewerDirectories.data()
    private val server = ViewerServer(
        directory = root,
        name = ViewerProtocol.name(name ?: ViewerDirectories.computerName()),
        vault = DesktopPairingVault(root, "viewer.bin"),
    )
    internal val controller = ViewerController(server, ViewerFiles())
    internal val platform: InspectorPlatform by lazy { DesktopInspectorPlatform(File(root, "platform")) }
    private val _incomingFiles = MutableStateFlow(emptyList<File>())
    internal val incomingFiles = _incomingFiles.asStateFlow()

    fun start() {
        HostedViewer.id = server.viewerId
        server.start()
    }

    fun open(file: File) {
        _incomingFiles.value += file
    }

    internal fun incomingFileTaken(file: File) {
        _incomingFiles.value -= file
    }

    override fun close() {
        server.close()
        controller.files.closeAll()
    }
}
