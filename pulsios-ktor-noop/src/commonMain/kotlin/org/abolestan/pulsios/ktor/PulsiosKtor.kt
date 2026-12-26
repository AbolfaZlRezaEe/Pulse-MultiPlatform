package org.abolestan.pulsios.ktor

import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.createClientPlugin

/** The release build replacement of the Pulsios Ktor plugin. Installing it does nothing. */
val PulsiosKtor: ClientPlugin<Unit> = createClientPlugin("PulsiosKtor") {}
