package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable
import org.abolestan.pulsios.InternalPulsiosApi

/**
 * One app launch, with the app and device it ran on.
 *
 * @property createdAt time in milliseconds since the epoch.
 * @property importedAt set when the session was opened from a `.pulsios` file.
 * @property archiveName the name of that file.
 */
@InternalPulsiosApi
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
