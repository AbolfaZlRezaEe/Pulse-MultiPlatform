package org.abolestan.pulsios

import org.abolestan.pulsios.capture.frameLocation
import kotlin.test.Test
import kotlin.test.assertEquals

class CallSiteTest {
    @Test
    fun `suspend function frame outcome should name the function file and line`() {
        val location = frameLocation(
            "1   Sample   0x1022458f7   kfun:com.example.network.NetworkManager.\$requestCOROUTINE\$1.invokeSuspend#internal" +
                " + 971 (/Users/me/data/src/NetworkManager.kt:210:32)",
        )
        assertEquals("NetworkManager.request", location.function)
        assertEquals("NetworkManager.kt", location.file)
        assertEquals(210, location.line)
    }

    @Test
    fun `lambda and plain frames outcome should name the enclosing function`() {
        val lambda = "kfun:com.example.Loader.Loader\$load\$1.\$invokeCOROUTINE\$0.invokeSuspend#internal + 623"
        val plain = "kfun:com.example.Loader#save(kotlin.String){} + 12"
        val private = "kfun:com.example.Loader.clear#internal + 107"
        assertEquals("Loader.load", frameLocation(lambda).function)
        assertEquals("Loader.save", frameLocation(plain).function)
        assertEquals("Loader.clear", frameLocation(private).function)
        assertEquals("", frameLocation(plain).file)
    }
}
