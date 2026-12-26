package org.abolestan.pulse.platform

internal actual fun createInspectorPlatform(): InspectorPlatform = AndroidInspectorPlatform(InspectorContext.application)

internal actual fun isPlatformReady(): Boolean = InspectorContext.isReady
