package org.abolestan.pulsios.sample

import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.abolestan.pulsios.capture.NetworkRecorder
import org.abolestan.pulsios.display.DefaultInspectorDelegate
import org.abolestan.pulsios.display.InspectorDelegate
import org.abolestan.pulsios.platform.DesktopInspectorPlatform
import org.abolestan.pulsios.remote.RemoteLogger
import org.abolestan.pulsios.remote.RemoteSettingsStorage
import org.abolestan.pulsios.store.InspectorStore
import org.abolestan.pulsios.ui.state.ConsoleSettings
import org.abolestan.pulsios.ui.state.InspectorController
import java.io.File
import java.nio.file.Files

internal object SampleInspector {
    private const val SESSION_ID = "0f8fad5b-d9cb-469f-a165-70867728950e"

    fun controller(
        directory: File = Files.createTempDirectory("inspector_sample").toFile(),
        delegate: InspectorDelegate = DefaultInspectorDelegate,
    ): InspectorController = emptyController(directory, delegate).also { SampleTraffic.fill(NetworkRecorder(it.store)) }

    fun emptyController(
        directory: File,
        delegate: InspectorDelegate = DefaultInspectorDelegate,
    ): InspectorController {
        val platform = DesktopInspectorPlatform(directory)
        val store = InspectorStore(
            fileSystem = FileSystem.SYSTEM,
            rootDirectory = directory.toOkioPath(),
            sessionLock = platform.sessionLock,
            session = platform.session(SESSION_ID, System.currentTimeMillis()),
            dispatcher = Dispatchers.IO.limitedParallelism(1),
        )
        val remoteLogger = RemoteLogger(
            store = store,
            session = platform.session(SESSION_ID, System.currentTimeMillis()),
            transport = SampleRemoteTransport,
            storage = RemoteSettingsStorage(FileSystem.SYSTEM, directory.toOkioPath()),
        )
        remoteLogger.start()
        val controller = InspectorController(
            store = store,
            platform = platform,
            computeDispatcher = Dispatchers.Unconfined,
            remoteLogger = remoteLogger,
            delegate = delegate,
        )
        controller.updateSettings { ConsoleSettings() }
        return controller
    }
}
