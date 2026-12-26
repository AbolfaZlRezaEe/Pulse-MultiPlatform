package org.abolestan.pulse.capture

import platform.Foundation.NSCachedURLResponse
import platform.Foundation.NSURLProtocol
import platform.Foundation.NSURLProtocolClientProtocol
import platform.Foundation.NSURLProtocolMeta
import platform.Foundation.NSURLRequest

internal class PulseUrlProtocol : NSURLProtocol {
    @OverrideInit
    constructor(
        request: NSURLRequest,
        cachedResponse: NSCachedURLResponse?,
        client: NSURLProtocolClientProtocol?,
    ) : super(request, cachedResponse, client)

    private var load: UrlProtocolLoad? = null

    override fun startLoading() {
        load = UrlProtocolLoad(this).also { it.start() }
    }

    override fun stopLoading() {
        load?.stop()
        load = null
    }

    companion object : NSURLProtocolMeta() {
        override fun canInitWithRequest(request: NSURLRequest): Boolean =
            request.URL?.scheme.orEmpty().lowercase().startsWith(UrlProtocolLoad.SCHEME_PREFIX) &&
                NSURLProtocol.propertyForKey(UrlProtocolLoad.HANDLED, inRequest = request) == null

        override fun canonicalRequestForRequest(request: NSURLRequest): NSURLRequest = request
    }
}
