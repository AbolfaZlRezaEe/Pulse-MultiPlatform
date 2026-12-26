package org.abolestan.pulsios

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/**
 * The full screen inspector. The launcher shortcut and the notification open it, and you can start it yourself:
 *
 * ```kotlin
 * context.startActivity(Intent(context, PulsiosActivity::class.java))
 * ```
 *
 * It is declared by the library's manifest. `Pulsios.isOpen` is `true` while it exists.
 */
class PulsiosActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        Pulsios.opened()
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        setContent {
            PulsiosScreen(onClose = ::finish)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Pulsios.closed()
    }
}
