package org.abolestan.pulsios

import androidx.compose.ui.uikit.EndEdgePanGestureBehavior
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

fun pulsiosViewController(onClose: () -> Unit): UIViewController = ComposeUIViewController(
    configure = { endEdgePanGestureBehavior = EndEdgePanGestureBehavior.Back },
) {
    PulsiosScreen(onClose = onClose)
}
