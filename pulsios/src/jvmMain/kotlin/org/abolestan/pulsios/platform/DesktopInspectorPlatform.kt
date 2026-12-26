package org.abolestan.pulsios.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.remote.DesktopRemoteTransport
import org.abolestan.pulsios.remote.RemoteTransport
import org.abolestan.pulsios.store.FileChannelSessionLock
import org.abolestan.pulsios.store.SessionLock
import org.abolestan.pulsios.PulsiosDesktop
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory
import org.apache.pdfbox.rendering.PDFRenderer
import java.awt.Color
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Font
import java.awt.Frame
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.swing.SwingUtilities

/** Desktop implementation of `InspectorPlatform`. Configure it with `PulsiosDesktop`. */
internal class DesktopInspectorPlatform(
    directory: File = PulsiosDesktop.directory ?: DesktopDirectories.cache(PulsiosDesktop.applicationName),
) : InspectorPlatform {
    private companion object {
        const val PREVIEW_DIRECTORY = "pulsios_preview"
        const val OPEN_TOOL = "xdg-open"
        const val SCALE = 2
        const val MARGIN = 32
        const val FONT_SIZE = 9
        const val LINE_HEIGHT = 12
        const val PAGE_LIMIT = 50
        const val RENDER_DPI = 144f
    }

    private val temporaryDirectory = File(System.getProperty("java.io.tmpdir"))

    override val fileSystem: FileSystem = FileSystem.SYSTEM
    override val rootDirectory: Path = directory.toOkioPath()
    override val sessionLock: SessionLock = FileChannelSessionLock()
    override val remoteTransport: RemoteTransport = DesktopRemoteTransport()

    override fun session(
        id: String,
        createdAt: Long,
    ): SessionRecord = SessionRecord(
        id = id,
        createdAt = createdAt,
        appName = PulsiosDesktop.applicationName,
        appVersion = System.getProperty("jpackage.app-version")
            ?: System.getProperty("java.version").orEmpty(),
        deviceName = System.getProperty("os.arch").orEmpty(),
        systemName = "${System.getProperty("os.name")} ${System.getProperty("os.version")}",
        appIdentifier = PulsiosDesktop.applicationName,
    )

    override fun removeLeftovers() {
        File(temporaryDirectory, PREVIEW_DIRECTORY).deleteRecursively()
    }

    override fun shareFile(
        name: String,
        data: ByteArray,
        mimeType: String,
    ) {
        if (DesktopOperatingSystem.current == DesktopOperatingSystem.WINDOWS) {
            WindowsInspectorDialogs.save(name = name, data = data)
            return
        }
        SwingUtilities.invokeLater {
            val dialog = FileDialog(null as Frame?, name, FileDialog.SAVE)
            dialog.file = name
            dialog.isVisible = true
            val directory = dialog.directory
            val file = dialog.file
            if (directory != null && file != null) File(directory, file).writeBytes(data)
        }
    }

    override fun copyText(text: String) {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    }

    override fun openInBrowser(html: ByteArray) {
        val directory = File(temporaryDirectory, PREVIEW_DIRECTORY).apply { mkdirs() }
        val file = File.createTempFile("preview", ".html", directory).apply {
            writeBytes(html)
            deleteOnExit()
        }
        if (DesktopOperatingSystem.current == DesktopOperatingSystem.LINUX) {
            runCatching { ProcessBuilder(OPEN_TOOL, file.absolutePath).start() }
        } else {
            runCatching { Desktop.getDesktop().browse(file.toURI()) }
        }
    }

    override fun renderPdf(content: StyledContent): ByteArray {
        val size = PDRectangle.A4
        val width = size.width.toInt() - MARGIN * 2
        val linesPerPage = (size.height.toInt() - MARGIN * 2) / LINE_HEIGHT
        val font = Font(Font.MONOSPACED, Font.PLAIN, FONT_SIZE)
        val pages = wrapped(content.text, font, width).chunked(linesPerPage).take(PAGE_LIMIT * 4)
        PDDocument().use { document ->
            pages.forEach { lines ->
                val page = PDPage(size)
                document.addPage(page)
                val image = BufferedImage(
                    size.width.toInt() * SCALE,
                    size.height.toInt() * SCALE,
                    BufferedImage.TYPE_BYTE_GRAY,
                )
                val graphics = image.createGraphics()
                graphics.color = Color.WHITE
                graphics.fillRect(0, 0, image.width, image.height)
                graphics.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON,
                )
                graphics.scale(SCALE.toDouble(), SCALE.toDouble())
                graphics.color = Color.BLACK
                graphics.font = font
                lines.forEachIndexed { index, line ->
                    if (line.isNotEmpty()) graphics.drawString(line, MARGIN, MARGIN + (index + 1) * LINE_HEIGHT)
                }
                graphics.dispose()
                PDPageContentStream(document, page).use {
                    it.drawImage(LosslessFactory.createFromImage(document, image), 0f, 0f, size.width, size.height)
                }
            }
            return ByteArrayOutputStream().also(document::save).toByteArray()
        }
    }

    override fun pdfPages(data: ByteArray): List<ImageBitmap> = runCatching {
        Loader.loadPDF(data).use { document ->
            val renderer = PDFRenderer(document)
            (0 until minOf(document.numberOfPages, PAGE_LIMIT)).map {
                renderer.renderImageWithDPI(it, RENDER_DPI).toComposeImageBitmap()
            }
        }
    }.getOrDefault(emptyList())

    private fun wrapped(
        text: String,
        font: Font,
        width: Int,
    ): List<String> {
        val context = BufferedImage(1, 1, BufferedImage.TYPE_BYTE_GRAY).createGraphics()
        val characterWidth = context.getFontMetrics(font).charWidth('m').coerceAtLeast(1)
        context.dispose()
        val columns = width / characterWidth
        return text.lineSequence().flatMap { line -> if (line.isEmpty()) listOf("") else line.chunked(columns) }.toList()
    }
}
