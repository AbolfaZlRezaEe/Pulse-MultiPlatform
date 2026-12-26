package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** Times of the phases of one round trip, in milliseconds since the epoch. `null` if unknown. */
@Serializable
data class TimingRecord(
    val fetchStart: Long? = null,
    val domainLookupStart: Long? = null,
    val domainLookupEnd: Long? = null,
    val connectStart: Long? = null,
    val secureConnectionStart: Long? = null,
    val secureConnectionEnd: Long? = null,
    val connectEnd: Long? = null,
    val requestStart: Long? = null,
    val requestEnd: Long? = null,
    val responseStart: Long? = null,
    val responseEnd: Long? = null,
)
