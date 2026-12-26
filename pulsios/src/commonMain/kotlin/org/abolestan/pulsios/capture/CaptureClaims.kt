package org.abolestan.pulsios.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.abolestan.pulsios.InternalPulsiosApi
import org.abolestan.pulsios.format.percentDecode

/** Used by the integrations so that a call seen by two layers is recorded once. */
@InternalPulsiosApi
object CaptureClaims {
    private const val SCHEME_SEPARATOR = "://"
    private const val SECURE_SCHEME = "https"
    private const val PLAIN_SCHEME = "http"
    private const val SECURE_WEB_SOCKET_SCHEME = "wss"
    private const val SECURE_PORT = ":443"
    private const val PLAIN_PORT = ":80"

    private val claims = MutableStateFlow<List<CaptureClaim>>(emptyList())

    fun open(
        id: String,
        method: String,
        url: String,
    ): CaptureClaim {
        val claim = CaptureClaim(id, key(method, url))
        claims.update { it + claim }
        return claim
    }

    fun take(
        method: String,
        url: String,
    ): String? {
        val key = key(method, url)
        while (true) {
            val current = claims.value
            val claim = current.firstOrNull { it.key == key } ?: return null
            if (claims.compareAndSet(current, current - claim)) return claim.id
        }
    }

    fun release(claim: CaptureClaim): Boolean {
        while (true) {
            val current = claims.value
            if (claim !in current) return false
            if (claims.compareAndSet(current, current - claim)) return true
        }
    }

    private fun key(
        method: String,
        url: String,
    ): String {
        val scheme = url.substringBefore(SCHEME_SEPARATOR).lowercase()
        val rest = url.substringAfter(SCHEME_SEPARATOR).substringBefore('#')
        val end = rest.indexOfFirst { it == '/' || it == '?' }.takeIf { it >= 0 } ?: rest.length
        val isSecure = scheme == SECURE_SCHEME || scheme == SECURE_WEB_SOCKET_SCHEME
        val authority = rest.substring(0, end)
            .substringAfterLast('@')
            .lowercase()
            .removeSuffix(if (isSecure) SECURE_PORT else PLAIN_PORT)
        val path = rest.substring(end).let { if (it.startsWith('/')) it else "/$it" }.removeSuffix("?")
        val normalizedScheme = if (isSecure) SECURE_SCHEME else PLAIN_SCHEME
        return "${method.uppercase()} $normalizedScheme$SCHEME_SEPARATOR$authority${percentDecode(path)}"
    }
}
