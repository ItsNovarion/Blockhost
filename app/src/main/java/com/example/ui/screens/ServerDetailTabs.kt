package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.GameServerEntity
import com.example.data.model.LocalFileInfo
import com.example.data.model.LogLevel
import com.example.data.model.ServerLogEntity
import com.example.data.model.ServerStatus
import com.example.data.model.ServerVersionCatalog
import com.example.data.model.TunnelStatus
import com.example.engine.FrpcConfigEngine
import com.example.engine.TermuxBridge
import com.example.ui.components.CopyableAddressRow
import com.example.ui.components.PanelCard
import com.example.ui.components.SelectionDropdownField
import com.example.ui.components.TunnelStatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatUptime
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.BlockHostViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ServerStatusTab(
    server: GameServerEntity,
    tunnel: FrpcTunnelEntity?,
    lanIp: String,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onProbeLocal: () -> Unit,
    onUpdateServer: (GameServerEntity) -> Unit,
    onOpenFrpcTab: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val isOnline = server.serverStatus == ServerStatus.ONLINE
    var editMotd by remember(server.id, server.motd) { mutableStateOf(server.motd) }
    var editRam by remember(server.id, server.ramMb) { mutableFloatStateOf(server.ramMb.toFloat()) }
    var editPvp by remember(server.id, server.pvpEnabled) { mutableStateOf(server.pvpEnabled) }
    var editOnlineMode by remember(server.id, server.onlineMode) { mutableStateOf(server.onlineMode) }
    var editMaxPlayers by remember(server.id, server.maxPlayers) { mutableStateOf(server.maxPlayers.toString()) }
    val parsedInitial = remember(server.id, server.version, server.gameType) {
        ServerVersionCatalog.parseEngineAndVersion(server.type, server.version)
    }
    var editEngine by remember(server.id, server.version) { mutableStateOf(parsedInitial.first) }
    var editVersion by remember(server.id, server.version) { mutableStateOf(parsedInitial.second) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Control bar
        item {
            PanelCard {
                Text("Steuerung", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val isWaiting = server.serverStatus == ServerStatus.WAITING
                    if (isOnline || isWaiting) {
                        Button(
                            onClick = onStop,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_stop_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stoppen")
                        }
                        FilledTonalButton(
                            onClick = if (isWaiting) onProbeLocal else onRestart,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                if (isWaiting) Icons.Rounded.NetworkCheck else Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isWaiting) "Port-Check" else "Neustart")
                        }
                    } else {
                        Button(
                            onClick = onStart,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_start_button"),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Starten")
                        }
                        OutlinedButton(
                            onClick = onProbeLocal,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Port-Check")
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MiniMeta("Laufzeit", formatUptime(server.lastStartedAt))
                    MiniMeta("RAM-Limit", "${server.ramMb} MB")
                    MiniMeta(
                        "TCP lokal",
                        if (server.localSocketReachable) "${server.lastLatencyMs} ms" else "Geschlossen",
                    )
                }
            }
        }

        // Honest runtime explanation & 1-tap Termux RUN_COMMAND bridge when port is closed
        if (!server.localSocketReachable) {
            item {
                val startCmd = TermuxBridge.buildServerStartCommand(server)
                val setupCmd = TermuxBridge.buildOneTimeSetupCommand(server.localPort)
                val termuxInstalled = remember(context) { TermuxBridge.isTermuxInstalled(context) }
                PanelCard(
                    borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.2f),
                ) {
                    Text(
                        text = "1-Tipp Start (minimal Termux)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Auf Port ${server.localPort} läuft noch kein Serverprozess. Richte Termux einmalig mit dem Ein-Zeilen-Befehl unten ein — danach startest du diesen Server per Tipp direkt im Hintergrund aus BlockHost, ohne Termux wieder zu öffnen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val res = TermuxBridge.launchServerInTermux(context, server, background = true)
                            res.onSuccess { msg ->
                                onMessage(msg)
                            }.onFailure { err ->
                                onMessage(err.message ?: "Termux-Start fehlgeschlagen")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("termux_quick_start_button"),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (termuxInstalled) {
                                "Im Hintergrund über Termux starten"
                            } else {
                                "Termux-Brücke starten (App fehlt)"
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    CopyableAddressRow(
                        label = "EINMALIGES SETUP (IN TERMUX EINFÜGEN)",
                        address = setupCmd,
                        accentColor = MaterialTheme.colorScheme.onSurface,
                        onCopy = {
                            copyToClipboard(context, "Termux Einmal-Setup", setupCmd)
                            onMessage("Einmal-Setup kopiert")
                        },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    CopyableAddressRow(
                        label = "MANUELLER STARTBEFEHL (PORT ${server.localPort})",
                        address = startCmd,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onCopy = {
                            copyToClipboard(context, "Server-Startbefehl", startCmd)
                            onMessage("Startbefehl kopiert")
                        },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Lege deine server.jar in ~/blockhost/server_${server.id}/ ab. Tipp danach oben auf 'Port-Check' — sobald Port ${server.localPort} antwortet, wechselt der Status auf grün Online.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Addresses
        item {
            PanelCard {
                Text("Verbindungsadressen", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                val lanAddress = "${if (lanIp.contains(".")) lanIp else "127.0.0.1"}:${server.localPort}"
                CopyableAddressRow(
                    label = "LOKALES NETZWERK (WLAN)",
                    address = lanAddress,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onCopy = {
                        copyToClipboard(context, "LAN-Adresse", lanAddress)
                        onMessage("LAN-Adresse kopiert: $lanAddress")
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (tunnel != null) {
                    CopyableAddressRow(
                        label = "ÖFFENTLICH (FRPC REVERSE-PROXY)",
                        address = tunnel.publicAddress,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onCopy = {
                            copyToClipboard(context, "Öffentliche Adresse", tunnel.publicAddress)
                            onMessage("Öffentliche Adresse kopiert")
                        },
                    )
                } else {
                    OutlinedButton(
                        onClick = onOpenFrpcTab,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("FRPC-Tunnel für Außen-Zugriff einrichten")
                    }
                }
            }
        }

        // Quick Settings
        item {
            PanelCard {
                Text("Schnelleinstellungen", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                val engineOptions = remember(server.gameType) { ServerVersionCatalog.enginesFor(server.type) }
                val versionOptions = remember(server.gameType, editEngine) {
                    ServerVersionCatalog.versionsFor(server.type, editEngine)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SelectionDropdownField(
                        label = "Engine",
                        selectedValue = editEngine,
                        options = engineOptions,
                        onSelected = { newEngine ->
                            editEngine = newEngine
                            val nextVersions = ServerVersionCatalog.versionsFor(server.type, newEngine)
                            if (editVersion !in nextVersions) editVersion = nextVersions.first()
                        },
                        modifier = Modifier.weight(1.15f),
                    )
                    SelectionDropdownField(
                        label = "Version",
                        selectedValue = editVersion,
                        options = versionOptions,
                        onSelected = { editVersion = it },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editMotd,
                    onValueChange = { editMotd = it },
                    label = { Text("MOTD / Server-Text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = editMaxPlayers,
                    onValueChange = { editMaxPlayers = it.filter(Char::isDigit).take(3) },
                    label = { Text("Maximale Spieler") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("RAM-Zuweisung", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${(editRam.roundToInt() / 128) * 128} MB",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = editRam,
                    onValueChange = { editRam = it },
                    valueRange = 256f..6144f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("PvP aktiviert", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = editPvp, onCheckedChange = { editPvp = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Online-Mode (Authentifizierung)", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = editOnlineMode, onCheckedChange = { editOnlineMode = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        onUpdateServer(
                            server.copy(
                                version = ServerVersionCatalog.formatCombined(editVersion, editEngine),
                                motd = editMotd.trim().ifBlank { server.motd },
                                maxPlayers = editMaxPlayers.toIntOrNull()?.coerceIn(1, 500) ?: server.maxPlayers,
                                ramMb = ((editRam.roundToInt() / 128) * 128).coerceAtLeast(256),
                                pvpEnabled = editPvp,
                                onlineMode = editOnlineMode,
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Speichern & Config aktualisieren")
                }
            }
        }
    }
}

@Composable
fun ServerConsoleTab(
    logs: List<ServerLogEntity>,
    onSendCommand: (String) -> Unit,
    onClearLogs: () -> Unit,
) {
    var command by remember { mutableStateOf("") }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.GERMAN) }
    val quickCmds = listOf("help", "status", "ip", "ping", "frpc", "save", "clear")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${logs.size} Einträge",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onClearLogs) {
                Icon(
                    Icons.Rounded.DeleteSweep,
                    contentDescription = "Konsole leeren",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Terminal output
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            if (logs.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Konsole ist leer.\nTippe 'help' für verfügbare Befehle.",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    reverseLayout = true,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(logs, key = { it.id }) { log ->
                        val color = when (log.logLevel) {
                            LogLevel.OK -> MaterialTheme.colorScheme.primary
                            LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
                            LogLevel.ERROR -> MaterialTheme.colorScheme.error
                            LogLevel.CMD -> MaterialTheme.colorScheme.secondary
                            LogLevel.INFO -> MaterialTheme.colorScheme.onSurface
                        }
                        Text(
                            text = "${timeFmt.format(Date(log.timestamp))} [${log.source}] ${log.message}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = color,
                        )
                    }
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(quickCmds) { q ->
                FilterChip(
                    selected = false,
                    onClick = { onSendCommand(q) },
                    label = { Text(q, fontFamily = JetBrainsMonoFamily) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = { Text("Befehl eingeben…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (command.isNotBlank()) {
                            onSendCommand(command)
                            command = ""
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("console_command_input"),
            )
            IconButton(
                onClick = {
                    if (command.isNotBlank()) {
                        onSendCommand(command)
                        command = ""
                    }
                },
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .testTag("console_send_button"),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Befehl senden",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun ServerFilesTab(
    server: GameServerEntity,
    viewModel: BlockHostViewModel,
    onImportClick: () -> Unit,
) {
    var files by remember { mutableStateOf<List<LocalFileInfo>>(emptyList()) }
    var selectedFile by remember { mutableStateOf<String?>(null) }
    var fileContent by remember { mutableStateOf("") }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(server.id, reloadKey) {
        files = viewModel.listFiles(server.id)
    }

    LaunchedEffect(selectedFile) {
        val target = selectedFile
        if (target != null) {
            fileContent = viewModel.readFile(server.id, target)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Lokale Server-Dateien", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "server_${server.id}/",
                        fontFamily = JetBrainsMonoFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(onClick = onImportClick) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import")
                }
            }
        }

        items(files, key = { it.name }) { file ->
            val isSelected = selectedFile == file.name
            PanelCard(
                onClick = { selectedFile = if (isSelected) null else file.name },
                borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Description,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file.name,
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = formatFileSize(file.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        val editing = selectedFile
        if (editing != null) {
            item {
                PanelCard {
                    Text(
                        text = "Editor: $editing",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = fileContent,
                        onValueChange = { fileContent = it },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        minLines = 8,
                        maxLines = 18,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.saveFile(server.id, editing, fileContent) {
                                    reloadKey++
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Speichern")
                        }
                        OutlinedButton(onClick = { selectedFile = null }) {
                            Text("Schließen")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ServerFrpcTab(
    server: GameServerEntity,
    tunnel: FrpcTunnelEntity?,
    globalConfig: FrpcGlobalConfig,
    onSaveTunnel: (FrpcTunnelEntity) -> Unit,
    onProbeTunnel: (Long) -> Unit,
    onDeleteTunnel: (FrpcTunnelEntity) -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    var serverAddr by remember(tunnel?.id) {
        mutableStateOf(tunnel?.serverAddr ?: globalConfig.serverAddr)
    }
    var serverPort by remember(tunnel?.id) {
        mutableStateOf((tunnel?.serverPort ?: globalConfig.serverPort).toString())
    }
    var remotePort by remember(tunnel?.id) {
        mutableStateOf((tunnel?.remotePort ?: server.localPort).toString())
    }
    var authToken by remember(tunnel?.id) {
        mutableStateOf(tunnel?.authToken ?: globalConfig.authToken)
    }
    var protocol by remember(tunnel?.id) {
        mutableStateOf(tunnel?.protocol ?: server.protocol)
    }
    var tls by remember(tunnel?.id) {
        mutableStateOf(tunnel?.tlsEnabled ?: globalConfig.tlsEnabled)
    }
    var enabled by remember(tunnel?.id) {
        mutableStateOf(tunnel?.enabled ?: true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (tunnel != null) {
            item {
                PanelCard(borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Tunnel-Status", style = MaterialTheme.typography.titleMedium)
                        TunnelStatusPill(tunnel.tunnelStatus)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    CopyableAddressRow(
                        label = "ÖFFENTLICHE SPIEL-ADRESSE",
                        address = tunnel.publicAddress,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onCopy = {
                            copyToClipboard(context, "FRPC Adresse", tunnel.publicAddress)
                            onMessage("Adresse kopiert: ${tunnel.publicAddress}")
                        },
                    )
                    if (tunnel.lastMessage.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = tunnel.lastMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onProbeTunnel(tunnel.id) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Relay testen")
                        }
                        OutlinedButton(
                            onClick = {
                                val toml = FrpcConfigEngine.generateTomlForTunnel(tunnel)
                                shareTextContent(context, "frpc.toml (${tunnel.proxyName})", toml)
                            },
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Teilen")
                        }
                    }
                }
            }
        }

        item {
            PanelCard {
                Text("FRPC Reverse-Proxy konfigurieren", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = serverAddr,
                    onValueChange = { serverAddr = it },
                    label = { Text("FRP-Server Host / IP") },
                    placeholder = { Text("frp.meinedomain.de") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = serverPort,
                        onValueChange = { serverPort = it.filter(Char::isDigit).take(5) },
                        label = { Text("FRP Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = remotePort,
                        onValueChange = { remotePort = it.filter(Char::isDigit).take(5) },
                        label = { Text("Öffentl. Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = authToken,
                    onValueChange = { authToken = it },
                    label = { Text("Auth-Token (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = protocol == "tcp", onClick = { protocol = "tcp" }, label = { Text("TCP") })
                    FilterChip(selected = protocol == "udp", onClick = { protocol = "udp" }, label = { Text("UDP") })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("TLS-Transport", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = tls, onCheckedChange = { tls = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Tunnel aktiv", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        onSaveTunnel(
                            FrpcTunnelEntity(
                                id = tunnel?.id ?: 0L,
                                serverId = server.id,
                                proxyName = tunnel?.proxyName ?: FrpcConfigEngine.sanitizeProxyName(server.name),
                                protocol = protocol,
                                localIp = "127.0.0.1",
                                localPort = server.localPort,
                                remotePort = remotePort.toIntOrNull() ?: server.localPort,
                                serverAddr = serverAddr.trim(),
                                serverPort = serverPort.toIntOrNull() ?: 7000,
                                authToken = authToken.trim(),
                                tlsEnabled = tls,
                                transportProtocol = globalConfig.transportProtocol,
                                enabled = enabled,
                                status = tunnel?.status ?: TunnelStatus.CONFIG_ONLY.name,
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tunnel speichern")
                }
                if (tunnel != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onDeleteTunnel(tunnel) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Tunnel entfernen")
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMeta(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
