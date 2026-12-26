package org.abolestan.pulsios.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import platform.Foundation.NSURL
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIDocumentPickerViewController
import platform.UniformTypeIdentifiers.UTTypeItem

@Composable
internal actual fun rememberArchivePicker(onPicked: (PickedArchive) -> Unit): () -> Unit {
    val presenter = LocalUIViewController.current
    val currentOnPicked by rememberUpdatedState(onPicked)
    val delegate = remember { ArchivePickerDelegate { currentOnPicked(it) } }
    return {
        val picker = UIDocumentPickerViewController(
            forOpeningContentTypes = listOf(UTTypeItem),
            asCopy = true,
        )
        picker.delegate = delegate
        presenter.presentViewController(picker, animated = true, completion = null)
    }
}

@Composable
internal actual fun rememberLocalNetworkRequest(onFinished: () -> Unit): () -> Unit = onFinished

@Composable
internal actual fun isMotionReduced(): Boolean = remember { UIAccessibilityIsReduceMotionEnabled() }

@Composable
internal actual fun rememberSettingsOpener(): (() -> Unit)? = {
    NSURL.URLWithString(UIApplicationOpenSettingsURLString)?.let {
        UIApplication.sharedApplication.openURL(it, options = emptyMap<Any?, Any>(), completionHandler = null)
    }
}
