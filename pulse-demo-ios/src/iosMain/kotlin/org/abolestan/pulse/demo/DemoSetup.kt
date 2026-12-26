package org.abolestan.pulse.demo

import org.abolestan.pulse.Pulse
import org.abolestan.pulse.sample.SampleStreams
import org.abolestan.pulse.sample.SampleTraffic

object DemoSetup {
    fun start() {
        Pulse.start()
        SampleStreams.fill(Pulse.recorder)
        SampleTraffic.fill(Pulse.recorder)
    }
}
