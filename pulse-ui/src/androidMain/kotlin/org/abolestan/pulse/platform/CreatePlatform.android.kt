package org.abolestan.pulse.platform

actual fun createInspectorPlatform(): InspectorPlatform = AndroidInspectorPlatform(InspectorContext.application)
