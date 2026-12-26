package org.abolestan.pulse.capture

import org.abolestan.pulse.model.RequestRecord
import org.abolestan.pulse.model.TransactionRecord

internal class OkHttpCall {
    var current = TransactionRecord(request = RequestRecord(url = "", method = ""))
    val transactions = mutableListOf<TransactionRecord>()
    var taskStart = System.currentTimeMillis()
}
