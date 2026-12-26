package org.abolestan.pulse.capture

import kotlin.concurrent.Volatile

internal object CallSiteFilter {
    @Volatile
    var ignoredPackages: Set<String> = emptySet()
}
