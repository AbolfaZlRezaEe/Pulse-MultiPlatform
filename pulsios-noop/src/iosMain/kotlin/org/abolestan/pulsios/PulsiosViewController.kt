package org.abolestan.pulsios

import platform.UIKit.UIViewController

/**
 * Returns an empty view controller. `onClose` is never called, so hide your entry to the inspector in release builds,
 * for example with `Pulsios.IS_AVAILABLE`.
 */
fun pulsiosViewController(onClose: () -> Unit): UIViewController = UIViewController()
