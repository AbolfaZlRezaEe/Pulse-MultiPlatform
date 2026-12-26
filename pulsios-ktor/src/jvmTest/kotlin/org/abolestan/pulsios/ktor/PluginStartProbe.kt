package org.abolestan.pulsios.ktor

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import org.abolestan.pulsios.Pulsios
import org.abolestan.pulsios.PulsiosDesktop
import java.io.File

object PluginStartProbe {

    @JvmStatic
    fun main(arguments: Array<String>) {
        PulsiosDesktop.directory = File(arguments[0])
        val before = Pulsios.isStarted
        val client = HttpClient(CIO) { install(PulsiosKtor) }
        println("$before ${Pulsios.isStarted}")
        client.close()
    }
}
