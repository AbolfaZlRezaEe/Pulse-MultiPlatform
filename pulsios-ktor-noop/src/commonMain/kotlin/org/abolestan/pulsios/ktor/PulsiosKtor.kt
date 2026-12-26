package org.abolestan.pulsios.ktor

import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.createClientPlugin

val PulsiosKtor: ClientPlugin<Unit> = createClientPlugin("PulsiosKtor") {}
