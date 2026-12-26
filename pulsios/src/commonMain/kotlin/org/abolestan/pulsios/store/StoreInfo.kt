package org.abolestan.pulsios.store

data class StoreInfo(
    val createdAt: Long,
    val messageCount: Int,
    val taskCount: Int,
    val blobsSize: Long,
    val totalSize: Long,
    val sizeLimit: Long,
)
