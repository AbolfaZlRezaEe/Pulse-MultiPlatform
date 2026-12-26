package org.abolestan.pulsios.store

/** Counts and sizes of the store, in bytes. */
internal data class StoreInfo(
    val createdAt: Long,
    val messageCount: Int,
    val taskCount: Int,
    val blobsSize: Long,
    val totalSize: Long,
    val sizeLimit: Long,
)
