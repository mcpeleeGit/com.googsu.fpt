package com.googsu.fpt.ftp

import com.googsu.fpt.data.FtpFile
import com.googsu.fpt.data.FtpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.charset.Charset
import java.util.Date

class FtpManager {

    private var ftpClient: FTPClient? = null
    private var currentServer: FtpServer? = null

    val isConnected: Boolean
        get() = ftpClient?.isConnected == true

    val connectedServer: FtpServer?
        get() = currentServer

    suspend fun connect(server: FtpServer): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            disconnect()
            val client = FTPClient().apply {
                setConnectTimeout(10000)
                setDataTimeout(30000)
            }
            client.connect(server.host, server.port)
            if (!client.login(server.username, server.password)) {
                throw IOException("로그인 실패")
            }
            client.enterLocalPassiveMode()
            client.setFileType(FTP.BINARY_FILE_TYPE)
            if (server.usePassiveMode) {
                client.enterLocalPassiveMode()
            }
            client.controlEncoding = "UTF-8"
            ftpClient = client
            currentServer = server
        }
    }

    fun disconnect() {
        try {
            ftpClient?.logout()
            ftpClient?.disconnect()
        } catch (_: Exception) { }
        ftpClient = null
        currentServer = null
    }

    suspend fun listFiles(path: String = "/"): Result<List<FtpFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val client = ftpClient ?: throw IOException("서버에 연결되어 있지 않습니다")
            val normalizedPath = path.ifEmpty { "/" }
            if (!client.changeWorkingDirectory(normalizedPath)) {
                throw IOException("경로를 찾을 수 없습니다: $normalizedPath")
            }
            val files = client.listFiles() ?: emptyArray()
            files.mapNotNull { ftpFile ->
                if (ftpFile.name == "." || ftpFile.name == "..") return@mapNotNull null
                FtpFile(
                    name = ftpFile.name,
                    path = "$normalizedPath${if (normalizedPath.endsWith("/")) "" else "/"}${ftpFile.name}",
                    isDirectory = ftpFile.isDirectory,
                    size = ftpFile.size,
                    modifiedDate = ftpFile.timestamp?.timeInMillis?.let { Date(it) }
                )
            }
        }
    }

    suspend fun changeDirectory(path: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            ftpClient?.changeWorkingDirectory(path) ?: false
        }
    }

    fun getCurrentDirectory(): String? = ftpClient?.printWorkingDirectory()

    suspend fun downloadFile(remotePath: String, localFile: File, onProgress: (Long, Long) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = ftpClient ?: throw IOException("서버에 연결되어 있지 않습니다")
                val fileName = remotePath.substringAfterLast("/")
                val remoteDir = remotePath.substringBeforeLast("/").ifEmpty { "/" }
                client.changeWorkingDirectory(remoteDir)
                val inputStream = client.retrieveFileStream(fileName)
                    ?: throw IOException("파일을 열 수 없습니다")
                try {
                    inputStream.use { input ->
                        FileOutputStream(localFile).use { output ->
                            val buffer = ByteArray(8192)
                            var totalRead: Long = 0
                            val fileSize = getFileSize(remotePath)
                            var bytesRead: Int
                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                totalRead += bytesRead
                                onProgress(totalRead, fileSize)
                            }
                        }
                    }
                } finally {
                    client.completePendingCommand()
                }
            }
        }

    suspend fun deleteFile(remotePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val client = ftpClient ?: throw IOException("서버에 연결되어 있지 않습니다")
            val fileName = remotePath.substringAfterLast("/")
            val remoteDir = remotePath.substringBeforeLast("/").ifEmpty { "/" }
            if (!client.changeWorkingDirectory(remoteDir)) {
                throw IOException("경로를 찾을 수 없습니다: $remoteDir")
            }
            if (!client.deleteFile(fileName)) {
                throw IOException("파일 삭제 실패: $fileName")
            }
        }
    }

    suspend fun readTextFile(
        remotePath: String,
        maxBytes: Int = 512 * 1024,
        charset: Charset = Charsets.UTF_8
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val client = ftpClient ?: throw IOException("서버에 연결되어 있지 않습니다")
            val fileName = remotePath.substringAfterLast("/")
            val remoteDir = remotePath.substringBeforeLast("/").ifEmpty { "/" }
            if (!client.changeWorkingDirectory(remoteDir)) {
                throw IOException("경로를 찾을 수 없습니다: $remoteDir")
            }
            val inputStream = client.retrieveFileStream(fileName)
                ?: throw IOException("파일을 열 수 없습니다")
            try {
                inputStream.use { input ->
                    val buffer = ByteArray(maxBytes + 1)
                    val bytesRead = input.read(buffer)
                    if (bytesRead <= 0) {
                        ""
                    } else {
                        val previewBytes = bytesRead.coerceAtMost(maxBytes)
                        val suffix = if (bytesRead > maxBytes) "\n\n... 내용이 길어 일부만 표시합니다." else ""
                        String(buffer, 0, previewBytes, charset) + suffix
                    }
                }
            } finally {
                client.completePendingCommand()
            }
        }
    }

    private fun getFileSize(remotePath: String): Long {
        val fileName = remotePath.substringAfterLast("/")
        val remoteDir = remotePath.substringBeforeLast("/").ifEmpty { "/" }
        ftpClient?.changeWorkingDirectory(remoteDir)
        val files = ftpClient?.listFiles() ?: return 0
        return files.find { it.name == fileName }?.size ?: 0
    }

    suspend fun uploadFile(localFile: File, remotePath: String, onProgress: (Long, Long) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = ftpClient ?: throw IOException("서버에 연결되어 있지 않습니다")
                val remoteDir = remotePath.substringBeforeLast("/").ifEmpty { "/" }
                val fileName = remotePath.substringAfterLast("/")
                ensureRemoteDirectory(client, remoteDir)
                client.changeWorkingDirectory(remoteDir)
                val fileSize = localFile.length()
                FileInputStream(localFile).use { input ->
                    val output = client.storeFileStream(fileName)
                        ?: throw IOException("업로드 실패")
                    try {
                        val buffer = ByteArray(8192)
                        var totalWritten: Long = 0
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            totalWritten += bytesRead
                            onProgress(totalWritten, fileSize)
                        }
                    } finally {
                        output.close()
                        client.completePendingCommand()
                    }
                }
            }
        }

    private fun ensureRemoteDirectory(client: FTPClient, path: String) {
        if (path == "/" || path.isEmpty()) return
        val parts = path.trimStart('/').split("/").filter { it.isNotEmpty() }
        var current = ""
        for (part in parts) {
            current = if (current.isEmpty()) "/$part" else "$current/$part"
            if (!client.changeWorkingDirectory(current)) {
                client.makeDirectory(current)
            }
        }
    }
}
