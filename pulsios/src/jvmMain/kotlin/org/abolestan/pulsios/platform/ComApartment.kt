package org.abolestan.pulsios.platform

import com.sun.jna.platform.win32.Ole32

internal object ComApartment {

    private const val CHANGED_MODE = 0x80010106.toInt()

    fun <T> use(
        block: () -> T,
    ): T {
        val result = Ole32.INSTANCE.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED).toInt()
        if (result != CHANGED_MODE) ComObject.checkResult(result)
        return try {
            block()
        } finally {
            if (result != CHANGED_MODE) Ole32.INSTANCE.CoUninitialize()
        }
    }
}
