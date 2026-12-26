package org.abolestan.pulsios

import androidx.compose.ui.uikit.EndEdgePanGestureBehavior
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/**
 * The inspector as a `UIViewController`, to present from UIKit or SwiftUI. Call it on the main thread.
 *
 * ```swift
 * struct PulsiosView: UIViewControllerRepresentable {
 *     let onClose: () -> Void
 *
 *     func makeUIViewController(context: Context) -> UIViewController {
 *         PulsiosViewControllerKt.pulsiosViewController(onClose: onClose)
 *     }
 *
 *     func updateUIViewController(_ controller: UIViewController, context: Context) {}
 * }
 * ```
 *
 * To call it from Swift, export the `pulsios` module in your framework. For Pulsios Viewer add
 * `NSLocalNetworkUsageDescription` and `_pulsios._tcp` in `NSBonjourServices` to `Info.plist`; for Pulse Pro remote
 * logging add `_pulse._tcp`.
 *
 * @param onClose called when the user closes the inspector. Dismiss the controller here.
 * @return a new view controller. In `pulsios-noop` it is empty and [onClose] is never called.
 */
fun pulsiosViewController(onClose: () -> Unit): UIViewController = ComposeUIViewController(
    configure = { endEdgePanGestureBehavior = EndEdgePanGestureBehavior.Back },
) {
    PulsiosScreen(onClose = onClose)
}
