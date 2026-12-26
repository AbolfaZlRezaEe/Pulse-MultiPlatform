package org.abolestan.pulsios.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.cinterop.CValue
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.useContents
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.remote.IosRemoteTransport
import org.abolestan.pulsios.remote.RemoteTransport
import org.abolestan.pulsios.store.PosixSessionLock
import org.abolestan.pulsios.store.SessionLock
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSize
import platform.CoreGraphics.CGSizeMake
import platform.CoreGraphics.CGContextScaleCTM
import platform.CoreGraphics.CGContextTranslateCTM
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSLibraryDirectory
import platform.Foundation.NSMutableData
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.PDFKit.PDFDocument
import platform.PDFKit.PDFPage
import platform.PDFKit.kPDFDisplayBoxMediaBox
import platform.UIKit.NSFontAttributeName
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIFont
import platform.UIKit.UIGraphicsBeginPDFContextToData
import platform.UIKit.UIGraphicsBeginPDFPage
import platform.UIKit.UIGraphicsEndPDFContext
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.drawInRect
import platform.UIKit.popoverPresentationController
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.memcpy

internal class IosInspectorPlatform : InspectorPlatform {
    private companion object {
        const val STORE_DIRECTORY = "pulsios"
        const val SHARE_DIRECTORY = "pulsios_share"
        const val PAGE_WIDTH = 595.0
        const val PAGE_HEIGHT = 842.0
        const val MARGIN = 32.0
        const val FONT_SIZE = 9.0
        const val LINES_PER_PAGE = 66
        const val COLUMNS = 96
        const val PAGE_LIMIT = 50
        const val PREVIEW_SCALE = 2.0
    }

    override val fileSystem: FileSystem = FileSystem.SYSTEM
    override val rootDirectory: Path = (
        NSSearchPathForDirectoriesInDomains(NSCachesDirectory, NSUserDomainMask, true).first() as String
        ).toPath() / STORE_DIRECTORY
    override val sessionLock: SessionLock = PosixSessionLock()
    override val remoteTransport: RemoteTransport = IosRemoteTransport()
    private val temporaryDirectory: Path = NSTemporaryDirectory().toPath()
    private val shareDirectory: Path = temporaryDirectory / SHARE_DIRECTORY

    override fun session(
        id: String,
        createdAt: Long,
    ): SessionRecord {
        fun info(key: String): String = NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String ?: ""
        val device = UIDevice.currentDevice
        return SessionRecord(
            id = id,
            createdAt = createdAt,
            appName = info("CFBundleDisplayName").ifEmpty { info("CFBundleName") },
            appVersion = "${info("CFBundleShortVersionString")} (${info("CFBundleVersion")})",
            deviceName = device.name,
            systemName = "${device.systemName} ${device.systemVersion}",
            appIdentifier = NSBundle.mainBundle.bundleIdentifier.orEmpty(),
        )
    }

    override fun removeLeftovers() {
        fileSystem.deleteRecursively(shareDirectory, mustExist = false)
    }

    override fun shareFile(
        name: String,
        data: ByteArray,
        mimeType: String,
    ) {
        val file = shareDirectory / name
        fileSystem.createDirectories(shareDirectory)
        fileSystem.write(file) { write(data) }
        val url = NSURL.fileURLWithPath(file.toString())
        dispatch_async(dispatch_get_main_queue()) {
            val presenter = topViewController() ?: return@dispatch_async
            val activity = UIActivityViewController(activityItems = listOf(url), applicationActivities = null)
            activity.popoverPresentationController?.sourceView = presenter.view
            presenter.view.bounds.useContents {
                activity.popoverPresentationController?.sourceRect =
                    CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0)
            }
            presenter.presentViewController(activity, animated = true, completion = null)
        }
    }

    override fun copyText(text: String) {
        UIPasteboard.generalPasteboard.string = text
    }

    override fun openInBrowser(html: ByteArray) {
        shareFile("preview.html", html, "text/html")
    }

    @Suppress("CAST_NEVER_SUCCEEDS")
    override fun renderPdf(content: StyledContent): ByteArray {
        val output = NSMutableData()
        val attributes = mapOf<Any?, Any?>(
            NSFontAttributeName to UIFont.fontWithName("Menlo", FONT_SIZE),
        )
        val pages = content.text.lineSequence()
            .flatMap { if (it.isEmpty()) listOf("") else it.chunked(COLUMNS) }
            .chunked(LINES_PER_PAGE)
            .take(PAGE_LIMIT * 4)
        val page = CGRectMake(0.0, 0.0, PAGE_WIDTH, PAGE_HEIGHT)
        UIGraphicsBeginPDFContextToData(output, page, null)
        pages.forEach { lines ->
            UIGraphicsBeginPDFPage()
            val body = lines.joinToString("\n") as NSString
            body.drawInRect(
                CGRectMake(MARGIN, MARGIN, PAGE_WIDTH - MARGIN * 2, PAGE_HEIGHT - MARGIN * 2),
                withAttributes = attributes,
            )
        }
        UIGraphicsEndPDFContext()
        return output.toByteArray()
    }

    override fun pdfPages(data: ByteArray): List<ImageBitmap> {
        val document = PDFDocument(data = data.toNSData())
        return (0 until minOf(document.pageCount.toInt(), PAGE_LIMIT)).mapNotNull { index ->
            val page: PDFPage = document.pageAtIndex(index.toULong()) ?: return@mapNotNull null
            val size: CValue<CGSize> = page.boundsForBox(kPDFDisplayBoxMediaBox).useContents {
                CGSizeMake(size.width * PREVIEW_SCALE, size.height * PREVIEW_SCALE)
            }
            val image = page.thumbnailOfSize(size, forBox = kPDFDisplayBoxMediaBox)
            UIImagePNGRepresentation(image)?.let {
                Image.makeFromEncoded(it.toByteArray()).toComposeImageBitmap()
            }
        }
    }

    private fun topViewController(): UIViewController? {
        val window = UIApplication.sharedApplication.connectedScenes
            .filterIsInstance<UIWindowScene>()
            .flatMap { it.windows.filterIsInstance<UIWindow>() }
            .firstOrNull { it.isKeyWindow() }
        var controller = window?.rootViewController
        while (controller?.presentedViewController != null) {
            controller = controller.presentedViewController
        }
        return controller
    }

    private fun ByteArray.toNSData(): NSData {
        if (isEmpty()) return NSData()
        return usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
    }

    private fun NSData.toByteArray(): ByteArray {
        val size = length.toInt()
        if (size == 0) return ByteArray(0)
        return ByteArray(size).also { array -> array.usePinned { memcpy(it.addressOf(0), bytes, length) } }
    }
}
