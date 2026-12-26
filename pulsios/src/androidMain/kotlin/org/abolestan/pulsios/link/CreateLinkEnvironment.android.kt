package org.abolestan.pulsios.link

import android.os.Build
import org.abolestan.pulsios.platform.InspectorContext
import org.abolestan.pulsios.platform.InspectorPlatform
import org.abolestan.pulsios.remote.AndroidRemoteTransport
import java.io.File

internal actual fun createLinkEnvironment(platform: InspectorPlatform): LinkEnvironment {
    val context = InspectorContext.application
    val isEmulator = Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish"
    return LinkEnvironment(
        transport = AndroidRemoteTransport(context, ViewerProtocol.SERVICE_TYPE),
        vault = AndroidPairingVault(File(context.noBackupFilesDir, "pulsios")),
        platformName = "Android",
        addresses = listOfNotNull("127.0.0.1", "10.0.2.2".takeIf { isEmulator }),
    )
}
