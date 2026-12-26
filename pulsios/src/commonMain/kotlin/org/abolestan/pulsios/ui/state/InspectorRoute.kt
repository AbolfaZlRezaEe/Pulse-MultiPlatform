package org.abolestan.pulsios.ui.state

import org.abolestan.pulsios.model.stream.StreamEventRecord

internal sealed interface InspectorRoute {
    data class Task(val id: String) : InspectorRoute

    data class Message(val id: String) : InspectorRoute

    data class Text(
        val taskId: String,
        val source: TextSource,
        val searchTerm: String = "",
        val matchIndex: Int = 0,
    ) : InspectorRoute

    data class Cookies(
        val taskId: String,
        val isRequest: Boolean,
    ) : InspectorRoute

    data class Metrics(val taskId: String) : InspectorRoute

    data class Transaction(
        val taskId: String,
        val index: Int,
    ) : InspectorRoute

    data class MessageDetails(val id: String) : InspectorRoute

    data class Stream(val taskId: String) : InspectorRoute

    data class StreamEvent(
        val taskId: String,
        val event: StreamEventRecord,
    ) : InspectorRoute

    data object StoreDetails : InspectorRoute
}
