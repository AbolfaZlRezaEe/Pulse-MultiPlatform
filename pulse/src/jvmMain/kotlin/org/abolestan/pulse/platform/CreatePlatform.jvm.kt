package org.abolestan.pulse.platform

internal actual fun createInspectorPlatform(): InspectorPlatform = DesktopInspectorPlatform()

internal actual fun isPlatformReady(): Boolean = true
