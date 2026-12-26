package org.abolestan.pulsios.model.stream

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import org.abolestan.pulsios.InternalPulsiosApi

/**
 * A stored stream event. A text payload is in [text]; a binary one that is not text is Base64 in [binary].
 * [isTruncated] is `true` if the payload was cut.
 */
@InternalPulsiosApi
@Immutable
@Serializable
data class StreamEventRecord(
    val index: Long,
    val createdAt: Long,
    val kind: StreamEventKind,
    val direction: StreamDirection,
    val name: String = "",
    val text: String = "",
    val binary: String? = null,
    val size: Long = 0,
    val attributes: Map<StreamAttribute, String> = emptyMap(),
    val isTruncated: Boolean = false,
) {
    val title: String
        get() = name.ifEmpty { kind.title }
}
