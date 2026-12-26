package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

@Serializable
enum class FetchType {
    NETWORK_LOAD,
    LOCAL_CACHE,
    SERVER_PUSH,
    UNKNOWN,
}
