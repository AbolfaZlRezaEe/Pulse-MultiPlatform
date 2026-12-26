package org.abolestan.pulsios.viewer

import org.abolestan.pulsios.store.InspectorStore
import java.io.File

internal class OpenedFile(
    val id: String,
    val name: String,
    val source: File,
    val directory: File,
    val store: InspectorStore,
    val sessionIds: Set<String>,
)
