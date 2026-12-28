package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.GameType
import com.example.ui.components.BundledImage
import com.example.ui.components.GameTypeIconTile
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.BlockHostViewModel

@Composable
fun ServerDetailScreen(
    serverId: Long,
    viewModel: BlockHostViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val mainState by viewModel.uiState.collectAsStateWithLifecycle()
    val server by viewModel.observeServer(serverId).collectAsStateWithLifecycle(initialValue = null)
    val tunnels by viewModel.observeTunnelsForServer(serverId).collectAsStateWithLifecycle(initialValue = emptyList())
    val logs by viewModel.observeLogsForServer(serverId).collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val activeServer = server
    if (activeServer == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Server wird geladen…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val displayName = resolveDisplayName(context.contentResolver, uri) ?: "import.txt"
            viewModel.importFile(serverId, uri, displayName) {}
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
        ) {
            // Compact atmospheric header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp),
            ) {
                if (activeServer.type == GameType.MINECRAFT_JAVA || activeServer.type == GameType.MINECRAFT_BEDROCK) {
                    BundledImage(
                        resId = R.drawable.img_game_minecraft,
                        contentDescription = activeServer.type.displayName,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    BundledImage(
                        resId = R.drawable.img_hero_server_ops,
                        contentDescription = activeServer.type.displayName,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x990B0F14),
                                    Color(0xE80B0F14),
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("detail_back_button"),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Zurück",
                                tint = Color(0xFFEDF2F7),
                            )
                        }
                        StatusPill(activeServer.serverStatus)
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("detail_delete_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "Server löschen",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GameTypeIconTile(activeServer.type)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeServer.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color(0xFFEDF2F7),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${activeServer.type.displayName} • ${activeServer.version} • :${activeServer.localPort}/${activeServer.protocol.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Tabs
            val tabs = listOf(
                "Status" to Icons.Rounded.Speed,
                "Konsole" to Icons.Rounded.Terminal,
                "Dateien" to Icons.Rounded.Folder,
                "FRPC" to Icons.Rounded.Hub,
            )
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                tabs.forEachIndexed { idx, (label, icon) ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        modifier = Modifier.testTag("detail_tab_$idx"),
                        text = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }

            when (selectedTab) {
                0 -> ServerStatusTab(
                    server = activeServer,
                    tunnel = tunnels.firstOrNull(),
                    lanIp = mainState.telemetry.lanIp,
                    onStart = { viewModel.startServer(serverId) },
                    onStop = { viewModel.stopServer(serverId) },
                    onRestart = { viewModel.restartServer(serverId) },
                    onProbeLocal = { viewModel.probeServerPort(serverId) },
                    onUpdateServer = { viewModel.updateServer(it) },
                    onOpenFrpcTab = { selectedTab = 3 },
                    onMessage = { viewModel.emitMessage(it) },
                )
                1 -> ServerConsoleTab(
                    logs = logs,
                    onSendCommand = { viewModel.sendConsoleCommand(serverId, it) },
                    onClearLogs = { viewModel.clearLogs(serverId) },
                )
                2 -> ServerFilesTab(
                    server = activeServer,
                    viewModel = viewModel,
                    onImportClick = { filePicker.launch(arrayOf("*/*")) },
                )
                3 -> ServerFrpcTab(
                    server = activeServer,
                    tunnel = tunnels.firstOrNull(),
                    globalConfig = mainState.globalFrpcConfig,
                    onSaveTunnel = { viewModel.upsertTunnel(it) },
                    onProbeTunnel = { viewModel.probeTunnel(it) },
                    onDeleteTunnel = { viewModel.deleteTunnel(it) },
                    onMessage = { viewModel.emitMessage(it) },
                )
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Server löschen?") },
            text = {
                Text("Der lokale Workspace, alle Konfigurationsdateien und verknüpfte FRPC-Tunnel von '${activeServer.name}' werden entfernt.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteServer(serverId, onDeleted = onBack)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Löschen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Abbrechen")
                }
            },
        )
    }
}

private fun resolveDisplayName(
    contentResolver: android.content.ContentResolver,
    uri: Uri,
): String? {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return c.getString(idx)
        }
    }
    return uri.lastPathSegment
}
