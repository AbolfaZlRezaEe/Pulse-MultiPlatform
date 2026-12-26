package org.abolestan.pulsios.platform

internal actual fun createInspectorPlatform(): InspectorPlatform = AndroidInspectorPlatform(InspectorContext.application)

internal actual fun isPlatformReady(): Boolean = InspectorContext.isReady
