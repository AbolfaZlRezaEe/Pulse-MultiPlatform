package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/** One network round trip with its connection details. */
@Serializable
data class TransactionRecord(
    val request: RequestRecord,
    val response: ResponseRecord? = null,
    val fetchType: FetchType = FetchType.NETWORK_LOAD,
    val timing: TimingRecord = TimingRecord(),
    val transferSize: TransferSizeRecord = TransferSizeRecord(),
    val networkProtocol: String? = null,
    val remoteAddress: String? = null,
    val remotePort: Int = 0,
    val localAddress: String? = null,
    val localPort: Int = 0,
    val tlsCipherSuite: String? = null,
    val tlsVersion: String? = null,
    val isCellular: Boolean = false,
    val isExpensive: Boolean = false,
    val isConstrained: Boolean = false,
    val isProxyConnection: Boolean = false,
    val isReusedConnection: Boolean = false,
    val isMultipath: Boolean = false,
)
