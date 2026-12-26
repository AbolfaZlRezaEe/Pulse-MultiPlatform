package org.abolestan.pulse

import android.os.Bundle
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class PulseActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        Pulse.opened()
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        setContent {
            PulseScreen(onClose = ::finish)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Pulse.closed()
    }
}
