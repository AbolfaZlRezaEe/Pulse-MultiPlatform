package org.abolestan.pulse

import androidx.compose.ui.uikit.EndEdgePanGestureBehavior
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

fun pulseViewController(onClose: () -> Unit): UIViewController = ComposeUIViewController(
    configure = { endEdgePanGestureBehavior = EndEdgePanGestureBehavior.Back },
) {
    PulseScreen(onClose = onClose)
}
