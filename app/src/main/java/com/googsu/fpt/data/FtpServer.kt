package com.googsu.fpt.data

import kotlinx.serialization.Serializable

@Serializable
data class FtpServer(
    val id: String,
    val host: String,
    val port: Int = 21,
    val username: String,
    val password: String,
    val usePassiveMode: Boolean = true,
    val displayName: String? = null,
) {
    val display: String get() = displayName ?: "$host:$port"
}
