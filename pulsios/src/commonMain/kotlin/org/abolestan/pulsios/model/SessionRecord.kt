package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

@Serializable
data class SessionRecord(
    val id: String,
    val createdAt: Long,
    val appName: String,
    val appVersion: String,
    val deviceName: String,
    val systemName: String,
    val appIdentifier: String = "",
    val importedAt: Long? = null,
    val archiveName: String? = null,
) {
    val isImported: Boolean
        get() = importedAt != null
}
