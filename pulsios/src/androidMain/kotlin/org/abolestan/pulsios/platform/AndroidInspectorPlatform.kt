package org.abolestan.pulsios.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.remote.AndroidRemoteTransport
import org.abolestan.pulsios.remote.RemoteTransport
import org.abolestan.pulsios.store.FileChannelSessionLock
import org.abolestan.pulsios.store.SessionLock
import java.io.ByteArrayOutputStream
import java.io.File

internal class AndroidInspectorPlatform(
    private val context: Context,
) : InspectorPlatform {
    private companion object {
        const val STORE_DIRECTORY = "pulsios"
        const val SHARE_DIRECTORY = "pulsios_share"
        const val AUTHORITY_SUFFIX = ".pulsios.files"
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN = 32
        const val TEXT_SIZE = 9f
        const val PAGE_LIMIT = 50
    }

    override val fileSystem: FileSystem = FileSystem.SYSTEM
    override val rootDirectory: Path = File(context.noBackupFilesDir, STORE_DIRECTORY).toOkioPath()
    override val sessionLock: SessionLock = FileChannelSessionLock()
    override val remoteTransport: RemoteTransport = AndroidRemoteTransport(context)

    override fun session(
        id: String,
        createdAt: Long,
    ): SessionRecord {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        @Suppress("DEPRECATION")
        val build = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode else info.versionCode
        return SessionRecord(
            id = id,
            createdAt = createdAt,
            appName = context.applicationInfo.loadLabel(context.packageManager).toString(),
            appVersion = "${info.versionName} ($build)",
            deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
            systemName = "Android ${Build.VERSION.RELEASE}",
            appIdentifier = context.packageName,
        )
    }

    override fun shareFile(
        name: String,
        data: ByteArray,
        mimeType: String,
    ) {
        val uri = FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, write(name, data))
        val send = Intent(Intent.ACTION_SEND)
            .setType(mimeType)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(name, uri)
        context.startActivity(
            Intent.createChooser(send, null)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    override fun copyText(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        runCatching { clipboard.setPrimaryClip(ClipData.newPlainText(null, text)) }
    }

    override fun openInBrowser(html: ByteArray) {
        shareFile("preview.html", html, "text/html")
    }

    override fun renderPdf(content: StyledContent): ByteArray {
        val paint = TextPaint().apply {
            textSize = TEXT_SIZE
            color = Color.BLACK
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }
        val width = PAGE_WIDTH - MARGIN * 2
        @Suppress("DEPRECATION")
        val layout = StaticLayout(content.text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1f, 0f, false)
        val height = PAGE_HEIGHT - MARGIN * 2
        val document = PdfDocument()
        var line = 0
        var number = 1
        while (line < layout.lineCount && number <= PAGE_LIMIT * 4) {
            val top = layout.getLineTop(line)
            var last = line
            while (last + 1 < layout.lineCount && layout.getLineBottom(last + 1) - top <= height) last++
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, number).create())
            page.canvas.translate(MARGIN.toFloat(), MARGIN.toFloat() - top)
            page.canvas.clipRect(0, top, width, layout.getLineBottom(last))
            layout.draw(page.canvas)
            document.finishPage(page)
            line = last + 1
            number++
        }
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }

    override fun pdfPages(data: ByteArray): List<ImageBitmap> = runCatching {
        val file = write("preview.pdf", data)
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                (0 until minOf(renderer.pageCount, PAGE_LIMIT)).map { index ->
                    renderer.openPage(index).use { page ->
                        val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap.asImageBitmap()
                    }
                }
            }
        }
    }.getOrDefault(emptyList())

    override fun removeLeftovers() {
        File(context.cacheDir, SHARE_DIRECTORY).deleteRecursively()
    }

    private fun write(
        name: String,
        data: ByteArray,
    ): File {
        val directory = File(context.cacheDir, SHARE_DIRECTORY).apply { mkdirs() }
        return File(directory, name).apply { writeBytes(data) }
    }
}
