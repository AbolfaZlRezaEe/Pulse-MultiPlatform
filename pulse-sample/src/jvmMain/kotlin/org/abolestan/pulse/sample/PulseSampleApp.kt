package org.abolestan.pulse.sample

import androidx.compose.ui.window.application
import org.abolestan.pulse.Pulse
import org.abolestan.pulse.PulseDesktop
import org.abolestan.pulse.PulseWindow

object PulseSampleApp {
    private const val APPLICATION_NAME = "Pulse Sample"

    @JvmStatic
    fun main(args: Array<String>) {
        PulseDesktop.applicationName = APPLICATION_NAME
        Pulse.start()
        SampleStreams.fill(Pulse.recorder)
        SampleTraffic.fill(Pulse.recorder)
        application {
            PulseWindow(
                isVisible = true,
                onCloseRequest = ::exitApplication,
            )
        }
    }
}
