package org.abolestan.pulse.capture

import kotlin.concurrent.Volatile

object CallSiteFilter {
    @Volatile
    var ignoredPackages: Set<String> = emptySet()
}
