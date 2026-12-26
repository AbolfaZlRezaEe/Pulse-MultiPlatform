package org.abolestan.pulsios.link

import com.sun.jna.platform.win32.Crypt32Util
import org.abolestan.pulsios.platform.DesktopOperatingSystem
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions

internal class DesktopPairingVault(
    private val directory: File,
    private val fileName: String = FILE_NAME,
) : PairingVault {
    private companion object {
        const val FILE_NAME = "viewer-link.bin"
        const val OWNER_ONLY = "rw-------"
    }

    private val isWindows = DesktopOperatingSystem.current == DesktopOperatingSystem.WINDOWS

    override fun read(): ByteArray? {
        val stored = File(directory, fileName).takeIf { it.isFile }?.readBytes() ?: return null
        return if (isWindows) Crypt32Util.cryptUnprotectData(stored) else stored
    }

    override fun write(data: ByteArray) {
        directory.mkdirs()
        val temporary = File(directory, "$fileName.tmp")
        temporary.delete()
        if (isWindows) {
            temporary.writeBytes(Crypt32Util.cryptProtectData(data))
        } else {
            val permissions = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(OWNER_ONLY))
            Files.createFile(temporary.toPath(), permissions)
            temporary.writeBytes(data)
        }
        Files.move(temporary.toPath(), File(directory, fileName).toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}
