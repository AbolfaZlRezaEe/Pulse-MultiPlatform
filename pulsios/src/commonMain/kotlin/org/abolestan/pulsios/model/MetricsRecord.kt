package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

/**
 * Timing of a request. Times are in milliseconds since the epoch. There is one transaction for each network round trip,
 * such as a redirect.
 */
@Serializable
data class MetricsRecord(
    val taskStart: Long,
    val taskEnd: Long,
    val redirectCount: Int = 0,
    val transactions: List<TransactionRecord> = emptyList(),
) {
    val transferSize: TransferSizeRecord
        get() = transactions.fold(TransferSizeRecord()) { total, transaction -> total + transaction.transferSize }
}
