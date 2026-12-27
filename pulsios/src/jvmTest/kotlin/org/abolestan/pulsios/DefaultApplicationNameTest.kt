package org.abolestan.pulsios

import org.abolestan.pulsios.platform.DefaultApplicationName
import kotlin.test.Test
import kotlin.test.assertEquals

class DefaultApplicationNameTest {

    @Test
    fun `packaged app outcome should use the executable name`() {
        assertEquals("Adad", DefaultApplicationName.from("/Applications/Adad.app/Contents/MacOS/Adad", "org.a.MainKt"))
        assertEquals("Adad", DefaultApplicationName.from("C:\\Program Files\\Adad\\Adad.exe", null))
    }

    @Test
    fun `jar launch outcome should use the jar name`() {
        assertEquals("my shop", DefaultApplicationName.from(null, "/home/a/my shop.jar --debug"))
    }

    @Test
    fun `class launch outcome should keep different apps apart`() {
        assertEquals("org.shop.Main", DefaultApplicationName.from(null, "org.shop.MainKt --debug"))
        assertEquals("org.chat.Main", DefaultApplicationName.from(null, "org.chat.MainKt"))
    }

    @Test
    fun `unknown launch outcome should use the library name`() {
        assertEquals("Pulsios", DefaultApplicationName.from(null, null))
    }
}
