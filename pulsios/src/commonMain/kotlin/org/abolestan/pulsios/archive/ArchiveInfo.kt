package org.abolestan.pulsios.archive

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.abolestan.pulsios.model.SessionRecord

internal class ArchiveInfo(
    private val storeId: String,
    private val session: SessionRecord?,
    private val messageCount: Int,
    private val taskCount: Int,
    private val blobCount: Int,
    private val blobsSize: Long,
    private val totalSize: Long,
    private val createdAt: Long,
) {
    companion object {
        private const val DEVICE = "deviceInfo"
        private const val APP = "appInfo"

        fun session(text: String): SessionRecord? = runCatching {
            val info = Json.parseToJsonElement(text).jsonObject
            val app = info[APP]?.jsonObject
            val device = info[DEVICE]?.jsonObject
            val version = text(app, "version")
            val build = text(app, "build")
            SessionRecord(
                id = "",
                createdAt = 0,
                appName = text(app, "name"),
                appVersion = if (build.isEmpty()) version else "$version ($build)",
                deviceName = text(device, "name"),
                systemName = "${text(device, "systemName")} ${text(device, "systemVersion")}".trim(),
                appIdentifier = text(app, "bundleIdentifier"),
            )
        }.getOrNull()

        private fun text(
            values: JsonObject?,
            key: String,
        ): String = values?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    }

    fun json(): String = buildJsonObject {
        put("storeId", storeId)
        put("storeVersion", PulseFormat.STORE_VERSION)
        put("creationDate", PulseFormat.date(createdAt))
        put("modifiedDate", PulseFormat.date(createdAt))
        put("messageCount", messageCount)
        put("taskCount", taskCount)
        put("blobCount", blobCount)
        put("totalStoreSize", totalSize)
        put("blobsSize", blobsSize)
        put("blobsDecompressedSize", blobsSize)
        put(APP, appInfo(session))
        put(DEVICE, deviceInfo(session))
    }.toString()
}
