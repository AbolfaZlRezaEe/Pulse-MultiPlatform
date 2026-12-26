package org.abolestan.pulsios.platform

import okio.Path.Companion.toPath
import platform.Foundation.NSURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.darwin.NSObject

internal class ArchivePickerDelegate(
    private val onPicked: (PickedArchive) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL ?: return
        onPicked(
            PickedArchive(
                file = url.path?.toPath() ?: return,
                name = url.lastPathComponent.orEmpty(),
                isTemporary = true,
            ),
        )
    }
}
