package org.abolestan.pulse.platform

import com.sun.jna.platform.win32.Ole32

internal object ComApartment {

    enum class Mode(val flag: Int) {
        MULTI_THREADED(Ole32.COINIT_MULTITHREADED),
        SINGLE_THREADED(Ole32.COINIT_APARTMENTTHREADED),
    }

    private const val CHANGED_MODE = 0x80010106.toInt()

    fun <T> use(
        mode: Mode = Mode.MULTI_THREADED,
        block: () -> T,
    ): T {
        val result = Ole32.INSTANCE.CoInitializeEx(null, mode.flag).toInt()
        if (result != CHANGED_MODE) ComObject.checkResult(result)
        return try {
            block()
        } finally {
            if (result != CHANGED_MODE) Ole32.INSTANCE.CoUninitialize()
        }
    }
}
