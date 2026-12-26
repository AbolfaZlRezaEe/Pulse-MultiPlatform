package org.abolestan.pulse.demo

import android.app.Application
import org.abolestan.pulse.Pulse
import org.abolestan.pulse.sample.SampleStreams
import org.abolestan.pulse.sample.SampleTraffic

class DemoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        SampleStreams.fill(Pulse.recorder)
        SampleTraffic.fill(Pulse.recorder)
    }
}
