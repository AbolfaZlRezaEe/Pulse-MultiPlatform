package org.abolestan.pulsios.link

import kotlin.concurrent.Volatile

internal object HostedViewer {
    @Volatile
    var id: String? = null
}
