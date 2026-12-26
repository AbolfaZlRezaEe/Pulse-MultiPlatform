package org.abolestan.pulsios.capture

import org.abolestan.pulsios.model.RequestRecord
import org.abolestan.pulsios.model.TransactionRecord

internal class OkHttpCall {
    var current = TransactionRecord(request = RequestRecord(url = "", method = ""))
    val transactions = mutableListOf<TransactionRecord>()
    var taskStart = System.currentTimeMillis()
}
