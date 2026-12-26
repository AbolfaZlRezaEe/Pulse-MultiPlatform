package org.abolestan.pulse.platform

internal actual fun createInspectorPlatform(): InspectorPlatform = IosInspectorPlatform()

internal actual fun isPlatformReady(): Boolean = true
