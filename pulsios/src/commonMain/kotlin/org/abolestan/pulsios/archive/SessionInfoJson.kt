package org.abolestan.pulsios.archive

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.abolestan.pulsios.model.SessionRecord

internal fun appInfo(session: SessionRecord?): JsonObject = buildJsonObject {
    if (session == null) return@buildJsonObject
    put("bundleIdentifier", session.appIdentifier)
    put("name", session.appName)
    put("version", session.appVersion.substringBefore(" ("))
    put("build", session.appVersion.substringAfter(" (", "").removeSuffix(")"))
}

internal fun deviceInfo(session: SessionRecord?): JsonObject = buildJsonObject {
    val system = session?.systemName.orEmpty()
    put("name", session?.deviceName.orEmpty())
    put("model", session?.deviceName.orEmpty())
    put("localizedModel", session?.deviceName.orEmpty())
    put("systemName", system.substringBeforeLast(' '))
    put("systemVersion", system.substringAfterLast(' ', ""))
}
