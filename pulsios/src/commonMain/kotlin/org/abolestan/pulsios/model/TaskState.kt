package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** Whether a request is running, succeeded or failed. */
@Serializable
enum class TaskState {
    PENDING,
    SUCCESS,
    FAILURE,
}
