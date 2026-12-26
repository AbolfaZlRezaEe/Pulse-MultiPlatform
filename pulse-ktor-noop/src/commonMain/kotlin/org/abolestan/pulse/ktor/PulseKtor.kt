package org.abolestan.pulse.ktor

import io.ktor.client.plugins.api.ClientPlugin
import io.ktor.client.plugins.api.createClientPlugin

val PulseKtor: ClientPlugin<Unit> = createClientPlugin("PulseKtor") {}
