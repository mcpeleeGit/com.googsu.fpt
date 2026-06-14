package com.googsu.fpt.data

import java.util.Date

data class FtpFile(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedDate: Date?,
)
