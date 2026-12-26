package org.abolestan.pulsios.remote

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.toKString
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.MutableStateFlow
import okio.IOException
import platform.Network._nw_parameters_configure_protocol_default_configuration
import platform.Network.nw_browse_descriptor_create_bonjour_service
import platform.Network.nw_browse_descriptor_set_include_txt_record
import platform.Network.nw_browse_result_copy_endpoint
import platform.Network.nw_browse_result_copy_txt_record_object
import platform.Network.nw_browse_result_t
import platform.Network.nw_browser_cancel
import platform.Network.nw_browser_create
import platform.Network.nw_browser_set_browse_results_changed_handler
import platform.Network.nw_browser_set_queue
import platform.Network.nw_browser_set_state_changed_handler
import platform.Network.nw_browser_start
import platform.Network.nw_browser_state_failed
import platform.Network.nw_browser_state_waiting
import platform.Network.nw_connection_create
import platform.Network.nw_endpoint_create_host
import platform.Network.nw_endpoint_get_bonjour_service_name
import platform.Network.nw_endpoint_t
import platform.Network.nw_error_get_error_code
import platform.Network.nw_error_get_error_domain
import platform.Network.nw_error_domain_dns
import platform.Network.nw_error_t
import platform.Network.nw_parameters_copy_default_protocol_stack
import platform.Network.nw_parameters_create
import platform.Network.nw_parameters_create_secure_tcp
import platform.Network.nw_parameters_set_include_peer_to_peer
import platform.Network.nw_parameters_t
import platform.Network.nw_protocol_stack_set_transport_protocol
import platform.Network.nw_tcp_create_options
import platform.Network.nw_tls_copy_sec_protocol_options
import platform.Network.nw_txt_record_access_key
import platform.Security.TLS_PSK_WITH_AES_128_GCM_SHA256
import platform.Security.sec_protocol_options_add_pre_shared_key
import platform.Security.sec_protocol_options_append_tls_ciphersuite
import platform.darwin.dispatch_data_create
import platform.darwin.dispatch_data_t
import platform.darwin.dispatch_queue_create

internal class IosRemoteTransport(
    private val serviceType: String = SERVICE_TYPE,
) : RemoteTransport {
    private companion object {
        const val SERVICE_TYPE = "_pulse._tcp"
        const val PROTECTED_KEY = "protected"
        const val QUEUE = "org.abolestan.pulsios.remote"
        const val POLICY_DENIED = -65570
    }

    private val queue = dispatch_queue_create(QUEUE, null)
    private val endpoints = MutableStateFlow<Map<String, nw_endpoint_t>>(emptyMap())

    override fun browse(): Flow<List<RemoteServer>> = callbackFlow {
        val descriptor = nw_browse_descriptor_create_bonjour_service(serviceType, null)
        nw_browse_descriptor_set_include_txt_record(descriptor, true)
        val parameters = nw_parameters_create()
        nw_parameters_set_include_peer_to_peer(parameters, true)
        val browser = nw_browser_create(descriptor, parameters)
        val servers = linkedMapOf<String, RemoteServer>()
        nw_browser_set_queue(browser, queue)
        nw_browser_set_state_changed_handler(browser) { state, error ->
            if (error != null && (state == nw_browser_state_waiting || state == nw_browser_state_failed)) {
                close(exception(error))
            }
        }
        nw_browser_set_browse_results_changed_handler(browser) { old, new, isBatchComplete ->
            old?.let(::endpoint)?.let { (name, _) ->
                servers -= name
                endpoints.value -= name
            }
            new?.let { result ->
                endpoint(result)?.let { (name, endpoint) ->
                    servers[name] = RemoteServer(name = name, isProtected = isProtected(result))
                    endpoints.value += name to endpoint
                }
            }
            if (isBatchComplete) trySend(servers.values.toList())
        }
        nw_browser_start(browser)
        awaitClose { nw_browser_cancel(browser) }
    }

    override suspend fun connect(
        server: RemoteServer,
        key: ByteArray?,
    ): RemoteChannel {
        val endpoint = if (server.host.isEmpty()) {
            endpoints.value[server.name] ?: throw IOException("The device is not available")
        } else {
            nw_endpoint_create_host(server.host, server.port.toString())
        }
        val connection = nw_connection_create(endpoint, parameters(key))
        return IosRemoteChannel(connection, queue).also { it.open() }
    }

    private fun parameters(key: ByteArray?): nw_parameters_t {
        if (key == null) return plainParameters()
        val parameters = nw_parameters_create_secure_tcp(
            { options ->
                val security = nw_tls_copy_sec_protocol_options(options)
                sec_protocol_options_add_pre_shared_key(security, data(key), data(RemoteKey.identity))
                sec_protocol_options_append_tls_ciphersuite(security, TLS_PSK_WITH_AES_128_GCM_SHA256.convert())
            },
            _nw_parameters_configure_protocol_default_configuration,
        )
        nw_parameters_set_include_peer_to_peer(parameters, true)
        return parameters
    }

    private fun plainParameters(): nw_parameters_t {
        val parameters = nw_parameters_create()
        val stack = nw_parameters_copy_default_protocol_stack(parameters)
        nw_protocol_stack_set_transport_protocol(stack, nw_tcp_create_options())
        nw_parameters_set_include_peer_to_peer(parameters, true)
        return parameters
    }

    private fun data(bytes: ByteArray): dispatch_data_t = bytes.usePinned {
        dispatch_data_create(it.addressOf(0), bytes.size.convert(), null, null)
    }

    private fun endpoint(result: nw_browse_result_t): Pair<String, nw_endpoint_t>? {
        val endpoint = nw_browse_result_copy_endpoint(result)
        val name = nw_endpoint_get_bonjour_service_name(endpoint)?.toKString() ?: return null
        return name to endpoint
    }

    private fun isProtected(result: nw_browse_result_t): Boolean {
        val record = nw_browse_result_copy_txt_record_object(result) ?: return false
        var value = ""
        nw_txt_record_access_key(record, PROTECTED_KEY) { _, _, bytes, size ->
            value = bytes?.readBytes(size.toInt())?.decodeToString().orEmpty()
            true
        }
        return value.toBoolean()
    }

    private fun exception(error: nw_error_t): Exception {
        val code = nw_error_get_error_code(error)
        val isDenied = nw_error_get_error_domain(error) == nw_error_domain_dns && code == POLICY_DENIED
        return if (isDenied) RemoteAccessException() else IOException("Network error $code")
    }
}
