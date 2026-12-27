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

/**
 * The Pulsios Viewer server: it receives the logs of phones and other computers on the local network, so your desktop
 * app can show them. Show it with [PulsiosViewerWindow] or [PulsiosViewerScreen].
 *
 * A device is paired once: both sides show a six digit code to compare and accept. The connection is encrypted.
 * The default port is 47632; another one is used if it is busy. Allow it through the firewall on Windows and Linux.
 *
 * ```kotlin
 * fun main() {
 *     val viewer = PulsiosViewer()
 *     application {
 *         PulsiosViewerWindow(viewer, onCloseRequest = ::exitApplication)
 *     }
 *     viewer.close()
 * }
 * ```
 *
 * In `pulsios-noop` it does nothing.
 *
 * @param directory where paired devices and their logs are kept. The default is the "Pulsios Viewer" application data
 * folder of the user.
 * @param name the name devices see. The default is the computer name.
 */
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

    /**
     * Starts listening and announces the viewer on the network. Calling it again does nothing. The viewer screen calls it.
     * If no port can be opened, the screen shows the failure.
     */
    fun start() {
        HostedViewer.id = server.viewerId
        server.start()
    }

    /**
     * Opens a `.pulsios` session file, read only. The file is loaded when the viewer screen is shown.
     *
     * @param file a file of at most 512 MB.
     */
    fun open(file: File) {
        _incomingFiles.value += file
    }

    internal fun incomingFileTaken(file: File) {
        _incomingFiles.value -= file
    }

    /**
     * Stops the server and closes opened files. It can block for up to 2 seconds. A closed viewer cannot be used again.
     * A started viewer keeps the JVM running until it is closed.
     */
    override fun close() {
        server.close()
        controller.files.closeAll()
    }
}
