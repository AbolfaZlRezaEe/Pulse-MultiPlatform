package org.abolestan.pulsios

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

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
