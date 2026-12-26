package org.abolestan.pulsios.platform

internal actual fun createInspectorPlatform(): InspectorPlatform = IosInspectorPlatform()

internal actual fun isPlatformReady(): Boolean = true
