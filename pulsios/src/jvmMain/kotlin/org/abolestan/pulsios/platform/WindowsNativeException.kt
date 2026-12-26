package org.abolestan.pulsios.platform

internal class WindowsNativeException(
    val result: Int,
) : Exception("Windows call failed with 0x%08X".format(result))
