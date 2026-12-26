package org.abolestan.pulsios.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.abolestan.pulsios.export.TextDocument
import org.abolestan.pulsios.format.StyledContent
import org.abolestan.pulsios.format.UrlParts
import org.abolestan.pulsios.format.formatBytes
import org.abolestan.pulsios.format.formatDuration
import org.abolestan.pulsios.format.formatTimestamp
import org.abolestan.pulsios.model.TransactionRecord
import org.abolestan.pulsios.resources.*
import org.abolestan.pulsios.ui.component.NavigationBar
import org.abolestan.pulsios.ui.state.InspectorController
import org.abolestan.pulsios.ui.theme.LocalInspectorColors
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun TransactionScreen(
    controller: InspectorController,
    transaction: TransactionRecord,
) {
    val labels = listOf(
        Res.string.inspector_url_components,
        Res.string.inspector_scheme,
        Res.string.inspector_port,
        Res.string.inspector_user,
        Res.string.inspector_password,
        Res.string.inspector_host,
        Res.string.inspector_path,
        Res.string.inspector_query,
        Res.string.inspector_fragment,
        Res.string.inspector_request_headers,
        Res.string.inspector_response_headers,
        Res.string.inspector_timing,
        Res.string.inspector_fetch_start,
        Res.string.inspector_domain_lookup_start,
        Res.string.inspector_domain_lookup_end,
        Res.string.inspector_connect_start,
        Res.string.inspector_secure_connect_start,
        Res.string.inspector_secure_connect_end,
        Res.string.inspector_connect_end,
        Res.string.inspector_request_start,
        Res.string.inspector_request_end,
        Res.string.inspector_response_start,
        Res.string.inspector_response_end,
        Res.string.inspector_data_transfer,
        Res.string.inspector_request_body,
        Res.string.inspector_request_body_encoded,
        Res.string.inspector_response_body,
        Res.string.inspector_response_body_decoded,
        Res.string.inspector_protocol,
        Res.string.inspector_network_protocol,
        Res.string.inspector_remote_address,
        Res.string.inspector_remote_port,
        Res.string.inspector_local_address,
        Res.string.inspector_local_port,
        Res.string.inspector_characteristics,
        Res.string.inspector_cellular,
        Res.string.inspector_expensive,
        Res.string.inspector_constrained,
        Res.string.inspector_proxy_connection,
        Res.string.inspector_reused_connection,
        Res.string.inspector_multipath,
        Res.string.inspector_security,
        Res.string.inspector_cipher_suite,
        Res.string.inspector_protocol_version,
        Res.string.inspector_yes,
        Res.string.inspector_no,
    ).associateWith { stringResource(it) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalInspectorColors.current.background),
    ) {
        NavigationBar(
            title = stringResource(Res.string.inspector_transaction_details),
            onBack = { controller.backButtonClicked() },
        )
        TextViewer(
            content = remember(transaction, labels) { transactionContent(transaction, labels) },
            dispatcher = controller.computeDispatcher,
        )
    }
}

private fun transactionContent(
    transaction: TransactionRecord,
    labels: Map<StringResource, String>,
): StyledContent {
    val document = TextDocument()
    fun label(resource: StringResource): String = labels.getValue(resource)
    fun section(
        title: StringResource,
        rows: List<Pair<StringResource, String?>>,
    ) {
        val present = rows.filter { !it.second.isNullOrEmpty() }
        if (present.isEmpty()) return
        document.heading(label(title))
        present.forEach { document.entry(label(it.first), it.second.orEmpty()) }
    }

    fun flag(value: Boolean): String = label(if (value) Res.string.inspector_yes else Res.string.inspector_no)

    val parts = UrlParts(transaction.request.url)
    section(
        Res.string.inspector_url_components,
        listOf(
            Res.string.inspector_scheme to parts.scheme,
            Res.string.inspector_port to parts.port,
            Res.string.inspector_user to parts.user,
            Res.string.inspector_password to parts.password,
            Res.string.inspector_host to parts.host,
            Res.string.inspector_path to parts.path,
            Res.string.inspector_query to parts.query,
            Res.string.inspector_fragment to parts.fragment,
        ),
    )
    listOf(
        Res.string.inspector_request_headers to transaction.request.headers,
        Res.string.inspector_response_headers to transaction.response?.headers.orEmpty(),
    ).forEach { (title, headers) ->
        document.heading("${label(title)} (${headers.size})")
        headers.entries.sortedBy { it.key.lowercase() }.forEach { document.entry(it.key, it.value) }
    }
    val timing = transaction.timing
    val base = timing.fetchStart
    var previous = base
    val moments = listOf(
        Res.string.inspector_fetch_start to timing.fetchStart,
        Res.string.inspector_domain_lookup_start to timing.domainLookupStart,
        Res.string.inspector_domain_lookup_end to timing.domainLookupEnd,
        Res.string.inspector_connect_start to timing.connectStart,
        Res.string.inspector_secure_connect_start to timing.secureConnectionStart,
        Res.string.inspector_secure_connect_end to timing.secureConnectionEnd,
        Res.string.inspector_connect_end to timing.connectEnd,
        Res.string.inspector_request_start to timing.requestStart,
        Res.string.inspector_request_end to timing.requestEnd,
        Res.string.inspector_response_start to timing.responseStart,
        Res.string.inspector_response_end to timing.responseEnd,
    ).map { (title, time) ->
        title to time?.let {
            val delta = previous?.let { last -> " (+${formatDuration(it - last, true)})" }.orEmpty()
            previous = it
            formatTimestamp(it) + delta
        }
    }
    section(Res.string.inspector_timing, moments)
    val size = transaction.transferSize
    section(
        Res.string.inspector_data_transfer,
        listOf(
            Res.string.inspector_request_headers to formatBytes(size.requestHeaderBytesSent),
            Res.string.inspector_request_body to formatBytes(size.requestBodyBytesBeforeEncoding),
            Res.string.inspector_request_body_encoded to formatBytes(size.requestBodyBytesSent),
            Res.string.inspector_response_headers to formatBytes(size.responseHeaderBytesReceived),
            Res.string.inspector_response_body to formatBytes(size.responseBodyBytesReceived),
            Res.string.inspector_response_body_decoded to formatBytes(size.responseBodyBytesAfterDecoding),
        ),
    )
    section(
        Res.string.inspector_protocol,
        listOf(
            Res.string.inspector_network_protocol to transaction.networkProtocol,
            Res.string.inspector_remote_address to transaction.remoteAddress,
            Res.string.inspector_remote_port to transaction.remotePort.takeIf { it > 0 }?.toString(),
            Res.string.inspector_local_address to transaction.localAddress,
            Res.string.inspector_local_port to transaction.localPort.takeIf { it > 0 }?.toString(),
        ),
    )
    section(
        Res.string.inspector_characteristics,
        listOf(
            Res.string.inspector_cellular to flag(transaction.isCellular),
            Res.string.inspector_expensive to flag(transaction.isExpensive),
            Res.string.inspector_constrained to flag(transaction.isConstrained),
            Res.string.inspector_proxy_connection to flag(transaction.isProxyConnection),
            Res.string.inspector_reused_connection to flag(transaction.isReusedConnection),
            Res.string.inspector_multipath to flag(transaction.isMultipath),
        ),
    )
    section(
        Res.string.inspector_security,
        listOf(
            Res.string.inspector_cipher_suite to transaction.tlsCipherSuite,
            Res.string.inspector_protocol_version to transaction.tlsVersion,
        ),
    )
    return document.build()
}
