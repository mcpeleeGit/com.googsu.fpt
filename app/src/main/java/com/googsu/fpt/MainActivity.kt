package com.googsu.fpt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import com.googsu.fpt.data.FtpServer
import com.googsu.fpt.data.ServerRepository
import com.googsu.fpt.data.TransferItem
import com.googsu.fpt.ftp.FtpManager
import com.googsu.fpt.ui.FilesTab
import com.googsu.fpt.ui.ServerTab
import com.googsu.fpt.ui.TransferTab
import com.googsu.fpt.ui.theme.FptTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val ftpManager = FtpManager()
        val serverRepository = ServerRepository(this)
        setContent {
            FptTheme {
                FptApp(
                    ftpManager = ftpManager,
                    serverRepository = serverRepository
                )
            }
        }
    }
}

@PreviewScreenSizes
@Composable
fun FptApp(
    ftpManager: FtpManager,
    serverRepository: ServerRepository
) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.SERVERS) }
    val servers by serverRepository.servers.collectAsState(initial = emptyList())
    val transfers = remember { mutableStateListOf<TransferItem>() }
    val scope = rememberCoroutineScope()
    var connectedServer by remember { mutableStateOf<FtpServer?>(null) }

    fun connectToServer(server: FtpServer) {
        scope.launch {
            ftpManager.connect(server)
            connectedServer = ftpManager.connectedServer
        }
    }

    fun disconnectFromServer() {
        ftpManager.disconnect()
        connectedServer = null
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach { dest ->
                item(
                    icon = {
                        Icon(
                            dest.icon,
                            contentDescription = dest.label
                        )
                    },
                    label = { androidx.compose.material3.Text(dest.label) },
                    selected = dest == currentDestination,
                    onClick = { currentDestination = dest }
                )
            }
        }
    ) {
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
            when (currentDestination) {
                AppDestinations.SERVERS -> ServerTab(
                    serverRepository = serverRepository,
                    ftpManager = ftpManager,
                    servers = servers,
                    connectedServer = connectedServer,
                    onConnect = { connectToServer(it) },
                    onDisconnect = { disconnectFromServer() },
                    modifier = Modifier.padding(innerPadding)
                )
                AppDestinations.FILES -> FilesTab(
                    ftpManager = ftpManager,
                    modifier = Modifier.padding(innerPadding)
                )
                AppDestinations.TRANSFERS -> TransferTab(
                    transfers = transfers,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

enum class AppDestinations(
    val label: String,
    val icon: ImageVector,
) {
    SERVERS("서버", Icons.Default.Cloud),
    FILES("파일", Icons.Default.Folder),
    TRANSFERS("전송", Icons.Default.Storage)
}
