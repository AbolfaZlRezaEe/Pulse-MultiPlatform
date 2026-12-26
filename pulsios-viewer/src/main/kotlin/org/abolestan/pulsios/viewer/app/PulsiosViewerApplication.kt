package org.abolestan.pulsios.viewer.app

import androidx.compose.ui.window.application
import org.abolestan.pulsios.PulsiosViewer
import org.abolestan.pulsios.PulsiosViewerWindow
import java.awt.Desktop
import java.io.File
import javax.imageio.ImageIO

object PulsiosViewerApplication {
    private const val ICON_RESOURCE = "/pulsios.png"
    private const val MAC_APPEARANCE_PROPERTY = "apple.awt.application.appearance"
    private const val MAC_APPEARANCE = "system"
    private const val MAC_NAME_PROPERTY = "apple.awt.application.name"
    private const val MAC_MENU_PROPERTY = "apple.laf.useScreenMenuBar"
    private const val NAME = "Pulsios Viewer"
    private const val DIRECTORY_PROPERTY = "pulsios.viewer.directory"

    @JvmStatic
    fun main(arguments: Array<String>) {
        System.setProperty(MAC_APPEARANCE_PROPERTY, MAC_APPEARANCE)
        System.setProperty(MAC_NAME_PROPERTY, NAME)
        System.setProperty(MAC_MENU_PROPERTY, true.toString())
        val viewer = PulsiosViewer(directory = System.getProperty(DIRECTORY_PROPERTY)?.let(::File))
        arguments.map(::File).filter(File::isFile).forEach(viewer::open)
        runCatching {
            Desktop.getDesktop().setOpenFileHandler { event -> event.files.forEach(viewer::open) }
        }
        val icons = listOfNotNull(javaClass.getResourceAsStream(ICON_RESOURCE)?.use(ImageIO::read))
        application(exitProcessOnExit = true) {
            PulsiosViewerWindow(
                viewer = viewer,
                onCloseRequest = {
                    viewer.close()
                    exitApplication()
                },
                iconImages = icons,
            )
        }
    }
}
