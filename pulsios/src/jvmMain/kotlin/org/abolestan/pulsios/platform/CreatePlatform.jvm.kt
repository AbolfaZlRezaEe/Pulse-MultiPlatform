package org.abolestan.pulsios.platform

internal actual fun createInspectorPlatform(): InspectorPlatform = DesktopInspectorPlatform()

internal actual fun isPlatformReady(): Boolean = true
