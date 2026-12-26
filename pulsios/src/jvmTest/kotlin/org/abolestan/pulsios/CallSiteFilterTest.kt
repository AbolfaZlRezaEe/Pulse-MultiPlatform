package org.abolestan.pulsios

import org.abolestan.pulsios.capture.CallSiteFilter
import org.abolestan.pulsios.capture.sourceLocation
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CallSiteFilterTest {
    private companion object {
        const val PULSIOS_CLASS = "org.abolestan.pulsios.Pulsios"
        const val LOGGER_PACKAGE = "com.example.logger"
        const val LOGGER_CLASS = "com.example.logger.Logger"
        const val SCREEN_CLASS = "com.example.app.Screen"
        const val LOGGER_FILE = "Logger.kt"
        const val SCREEN_FILE = "Screen.kt"
        const val LOGGER_LINE = 20
        const val SCREEN_LINE = 30
    }

    private fun callSite(): Throwable = Throwable().apply {
        stackTrace = arrayOf(
            StackTraceElement(PULSIOS_CLASS, "log", "Pulsios.kt", 10),
            StackTraceElement(LOGGER_CLASS, "log", LOGGER_FILE, LOGGER_LINE),
            StackTraceElement(SCREEN_CLASS, "render", SCREEN_FILE, SCREEN_LINE),
        )
    }

    @AfterTest
    fun tearDown() {
        CallSiteFilter.ignoredPackages = emptySet()
    }

    @Test
    fun `default packages outcome should locate the logger frame`() {
        val location = sourceLocation(callSite())

        assertEquals(LOGGER_FILE, location?.file)
        assertEquals("Logger.log", location?.function)
        assertEquals(LOGGER_LINE, location?.line)
    }

    @Test
    fun `ignored package outcome should skip to the screen frame`() {
        CallSiteFilter.ignoredPackages = setOf(LOGGER_PACKAGE)

        val location = sourceLocation(callSite())

        assertEquals(SCREEN_FILE, location?.file)
        assertEquals("Screen.render", location?.function)
        assertEquals(SCREEN_LINE, location?.line)
    }

    @Test
    fun `all frames ignored outcome should return null`() {
        CallSiteFilter.ignoredPackages = setOf("com.example")

        assertNull(sourceLocation(callSite()))
    }
}
