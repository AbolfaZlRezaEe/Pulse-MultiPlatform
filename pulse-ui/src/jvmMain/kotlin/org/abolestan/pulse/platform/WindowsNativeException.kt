package org.abolestan.pulse.platform

internal class WindowsNativeException(
    val result: Int,
) : Exception("Windows call failed with 0x%08X".format(result)) {

    private companion object {
        const val E_ACCESS_DENIED = 0x80070005.toInt()
    }

    val isAccessDenied: Boolean
        get() = result == E_ACCESS_DENIED
}
