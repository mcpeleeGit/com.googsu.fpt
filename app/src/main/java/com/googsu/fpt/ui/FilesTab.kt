package com.googsu.fpt.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.googsu.fpt.data.FtpFile
import com.googsu.fpt.ftp.FtpManager
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesTab(
    ftpManager: FtpManager,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pathStack = remember { mutableStateListOf("/") }
    var files by remember { mutableStateOf<List<FtpFile>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isFileActionRunning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedFile by remember { mutableStateOf<FtpFile?>(null) }
    var fileContentTitle by remember { mutableStateOf<String?>(null) }
    var fileContent by remember { mutableStateOf<String?>(null) }
    var fileToDelete by remember { mutableStateOf<FtpFile?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
    uri?.let {
        context.contentResolver.openInputStream(it)?.use { input ->
            val fileName = context.getFileName(it) ?: "upload"
                val currentPath = pathStack.last()
                val remotePath = if (currentPath.endsWith("/")) "$currentPath$fileName" else "$currentPath/$fileName"
                val tempFile = File(context.cacheDir, fileName)
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
                scope.launch {
                    isLoading = true
                    ftpManager.uploadFile(tempFile, remotePath) { _, _ -> }
                        .onSuccess {
                            errorMessage = null
                            ftpManager.listFiles(pathStack.last()).onSuccess { files = it }
                        }
                        .onFailure { errorMessage = it.message }
                    isLoading = false
                    tempFile.delete()
                }
            }
        }
    }

    fun loadFiles() {
        scope.launch {
            isLoading = true
            errorMessage = null
            ftpManager.listFiles(pathStack.last())
                .onSuccess {
                    files = it
                    selectedFile = selectedFile?.let { selected ->
                        it.find { file -> file.path == selected.path && !file.isDirectory }
                    }
                }
                .onFailure { errorMessage = it.message ?: "로드 실패" }
            isLoading = false
        }
    }

    fun downloadSelectedFile(file: FtpFile) {
        scope.launch {
            isFileActionRunning = true
            errorMessage = null
            val downloadDir = File(context.getExternalFilesDir(null), "Downloads")
            downloadDir.mkdirs()
            val localFile = File(downloadDir, file.name)
            ftpManager.downloadFile(file.path, localFile) { _, _ -> }
                .onSuccess {
                    errorMessage = "다운로드 완료: ${localFile.absolutePath}"
                }
                .onFailure { errorMessage = it.message ?: "다운로드 실패" }
            isFileActionRunning = false
        }
    }

    fun showSelectedFileContent(file: FtpFile) {
        scope.launch {
            isFileActionRunning = true
            errorMessage = null
            ftpManager.readTextFile(file.path)
                .onSuccess {
                    fileContentTitle = file.name
                    fileContent = it.ifEmpty { "(빈 파일)" }
                }
                .onFailure { errorMessage = it.message ?: "내용 확인 실패" }
            isFileActionRunning = false
        }
    }

    fun deleteSelectedFile(file: FtpFile) {
        scope.launch {
            isFileActionRunning = true
            errorMessage = null
            ftpManager.deleteFile(file.path)
                .onSuccess {
                    selectedFile = null
                    fileToDelete = null
                    errorMessage = "삭제 완료: ${file.name}"
                    ftpManager.listFiles(pathStack.last()).onSuccess { files = it }
                }
                .onFailure { errorMessage = it.message ?: "삭제 실패" }
            isFileActionRunning = false
        }
    }

    LaunchedEffect(pathStack.last(), ftpManager.isConnected) {
        if (ftpManager.isConnected) {
            loadFiles()
        } else {
            files = emptyList()
            selectedFile = null
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = pathStack.last().ifEmpty { "/" },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Text(
                            text = if (ftpManager.isConnected) ftpManager.connectedServer?.display ?: "" else "연결되지 않음",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (pathStack.size > 1) {
                        IconButton(onClick = {
                            pathStack.removeAt(pathStack.size - 1)
                        }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "뒤로")
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { loadFiles() },
                        enabled = ftpManager.isConnected
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "새로고침")
                    }
                    IconButton(
                        onClick = { filePicker.launch("*/*") },
                        enabled = ftpManager.isConnected
                    ) {
                        Icon(Icons.Default.Upload, contentDescription = "업로드")
                    }
                }
            )
        },
        bottomBar = {
            selectedFile?.let { file ->
                FileActionBar(
                    file = file,
                    isRunning = isFileActionRunning,
                    onDownload = { downloadSelectedFile(file) },
                    onDelete = { fileToDelete = file },
                    onView = { showSelectedFileContent(file) },
                    onClear = { selectedFile = null }
                )
            }
        }
    ) { padding ->
        if (!ftpManager.isConnected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "서버 탭에서 FTP 서버에 연결하세요",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        } else if (isLoading && files.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(modifier = Modifier.padding(padding)) {
                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (pathStack.size > 1) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        pathStack.removeAt(pathStack.size - 1)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = null)
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(".. 상위 폴더")
                                }
                            }
                        }
                    }
                    items(files) { file ->
                        val isSelected = selectedFile?.path == file.path
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (file.isDirectory) {
                                        selectedFile = null
                                        pathStack.add(file.path)
                                    } else {
                                        selectedFile = if (isSelected) null else file
                                    }
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (file.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = if (file.isDirectory) "폴더" else formatFileSize(file.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fileContent?.let { content ->
        AlertDialog(
            onDismissRequest = {
                fileContent = null
                fileContentTitle = null
            },
            title = { Text(fileContentTitle ?: "내용 확인") },
            text = {
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    item {
                        Text(
                            text = content,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    fileContent = null
                    fileContentTitle = null
                }) {
                    Text("닫기")
                }
            }
        )
    }

    fileToDelete?.let { file ->
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("파일 삭제") },
            text = { Text("${file.name} 파일을 삭제할까요?") },
            confirmButton = {
                TextButton(
                    onClick = { deleteSelectedFile(file) },
                    enabled = !isFileActionRunning
                ) {
                    Text("삭제")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { fileToDelete = null },
                    enabled = !isFileActionRunning
                ) {
                    Text("취소")
                }
            }
        )
    }
}

@Composable
private fun FileActionBar(
    file: FtpFile,
    isRunning: Boolean,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
    onView: () -> Unit,
    onClear: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                    Text(
                        text = formatFileSize(file.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onClear,
                    enabled = !isRunning
                ) {
                    Icon(Icons.Default.Close, contentDescription = "선택 해제")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDownload,
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("다운로드")
                }
                Button(
                    onClick = onView,
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("내용")
                }
                Button(
                    onClick = onDelete,
                    enabled = !isRunning,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("삭제")
                }
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${(bytes / 1024.0).roundToInt()} KB"
        bytes < 1024 * 1024 * 1024 -> "${(bytes / (1024.0 * 1024)).roundToInt()} MB"
        else -> "${(bytes / (1024.0 * 1024 * 1024)).roundToInt()} GB"
    }
}

private fun Context.getFileName(uri: android.net.Uri): String? {
    var name: String? = null
    contentResolver.query(
        uri,
        arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
        null, null, null
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) name = cursor.getString(idx)
        }
    }
    return name
}
