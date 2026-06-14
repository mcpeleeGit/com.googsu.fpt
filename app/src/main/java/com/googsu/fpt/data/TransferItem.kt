package com.googsu.fpt.data

import java.util.UUID

enum class TransferDirection { UPLOAD, DOWNLOAD }
enum class TransferStatus { PENDING, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED }

data class TransferItem(
    val id: String = UUID.randomUUID().toString(),
    val direction: TransferDirection,
    val localPath: String,
    val remotePath: String,
    val fileName: String,
    val totalBytes: Long,
    var transferredBytes: Long = 0,
    var status: TransferStatus = TransferStatus.PENDING,
    var errorMessage: String? = null,
    val serverId: String,
) {
    val progress: Float
        get() = if (totalBytes > 0) (transferredBytes.toFloat() / totalBytes) else 0f
}
