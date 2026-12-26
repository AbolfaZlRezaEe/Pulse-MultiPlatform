package org.abolestan.pulsios.model

import kotlinx.serialization.Serializable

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
