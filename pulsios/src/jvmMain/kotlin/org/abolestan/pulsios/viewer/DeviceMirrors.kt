package org.abolestan.pulsios.viewer

import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.model.SessionRecord
import org.abolestan.pulsios.store.FileChannelSessionLock
import org.abolestan.pulsios.store.InspectorStore
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal class DeviceMirrors(
    private val directory: File,
) {
    private val stores = ConcurrentHashMap<String, InspectorStore>()
    private val sessionLock = FileChannelSessionLock()

    fun directory(deviceId: String): File = File(directory, deviceId)

    fun open(
        deviceId: String,
        session: SessionRecord,
    ): InspectorStore = synchronized(stores) {
        val current = stores[deviceId]
        if (current != null && current.currentSessionId == session.id) return current
        current?.shutdown()
        val store = InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = directory(deviceId).toOkioPath(),
            sessionLock = sessionLock,
            session = session,
            dispatcher = Dispatchers.IO.limitedParallelism(1),
        )
        store.resumesCurrentSession = true
        store.loadHistory()
        stores[deviceId] = store
        store
    }

    suspend fun remove(deviceId: String) {
        val store = synchronized(stores) { stores.remove(deviceId) }
        store?.awaitIdle()
        store?.shutdown()
        directory(deviceId).deleteRecursively()
    }

    fun close() {
        stores.values.forEach(InspectorStore::shutdown)
        stores.clear()
    }
}
