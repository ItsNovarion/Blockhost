package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.TunnelStatus
import com.example.engine.FrpcConfigEngine
import com.example.engine.TermuxBridge
import com.example.ui.components.BundledImage
import com.example.ui.components.CopyableAddressRow
import com.example.ui.components.PanelCard
import com.example.ui.components.TunnelStatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.components.shareTextContent
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.MainUiState

@Composable
fun FrpcScreen(
    state: MainUiState,
    onAddOrUpdateTunnel: (FrpcTunnelEntity) -> Unit,
    onDeleteTunnel: (FrpcTunnelEntity) -> Unit,
    onProbeTunnel: (Long) -> Unit,
    onProbeAll: () -> Unit,
    onStartFrpc: () -> Unit,
    onStopFrpc: () -> Unit,
    onSaveGlobalToml: (String) -> Unit,
    onPollAdminApi: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showTunnelDialog by remember { mutableStateOf(false) }
    var editingTunnel by remember { mutableStateOf<FrpcTunnelEntity?>(null) }
    var editableToml by remember(state.globalTomlPreview) { mutableStateOf(state.globalTomlPreview) }
    var showTomlEditor by remember { mutableStateOf(false) }

    LaunchedEffect(state.globalTomlPreview) {
        if (!showTomlEditor) {
            editableToml = state.globalTomlPreview
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Visual Banner
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 8.5f),
                    ) {
                        BundledImage(
                            resId = R.drawable.img_game_frpc_tunnel,
                            contentDescription = "FRPC Reverse Proxy Tunnel",
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0x660B0F14),
                                            Color(0xEA0B0F14),
                                        )
                                    )
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (state.frpcProcessRunning) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                    },
                                ) {
                                    Text(
                                        text = if (state.frpcProcessRunning) "FRPC LÄUFT" else "FRPC TUNNEL-HUB",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.frpcProcessRunning) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Text(
                                    text = "${state.enabledTunnelsCount} aktiv",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                )
                            }

                            Column {
                                Text(
                                    text = "Fast-Reverse-Proxy",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFFEDF2F7),
                                )
                                Text(
                                    text = "Erreichbarkeit über NAT & Mobilfunk per TCP/UDP-Tunnel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (state.frpcProcessRunning) {
                                        Button(
                                            onClick = onStopFrpc,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                            ),
                                            modifier = Modifier.testTag("frpc_stop_button"),
                                        ) {
                                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Stoppen")
                                        }
                                    } else {
                                        Button(
                                            onClick = onStartFrpc,
                                            modifier = Modifier.testTag("frpc_start_button"),
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("FRPC starten")
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = onProbeAll,
                                        enabled = !state.isProbingTunnels,
                                        modifier = Modifier.testTag("frpc_probe_all_button"),
                                    ) {
                                        if (state.isProbingTunnels) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                            )
                                        } else {
                                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Alle prüfen")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Runtime detection notice (honest status!)
            item {
                val found = state.runtimeCheck.frpcBinaryFound
                PanelCard(
                    borderColor = if (found) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                    },
                    containerColor = if (found) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.22f)
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = if (found) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                            contentDescription = null,
                            tint = if (found) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (found) "Lokales frpc-Binary erkannt" else "Config- & Termux-Companion-Modus",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (found) {
                                    state.runtimeCheck.frpcVersionText
                                } else {
                                    "Kein natives frpc-Binary im APK gebündelt. BlockHost erstellt deine fertige frpc.toml, führt echte TCP-Relay-Checks durch und bietet 1-Tipp-Export für Termux."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!found && state.globalTomlPath.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                val termuxCmd = FrpcConfigEngine.buildTermuxCommand(state.globalTomlPath)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            val res = TermuxBridge.launchFrpcInTermux(context, editableToml)
                                            res.onSuccess(onMessage).onFailure {
                                                onMessage(it.message ?: "FRPC-Start in Termux fehlgeschlagen")
                                            }
                                        },
                                        modifier = Modifier.testTag("frpc_termux_bg_start_button"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Per Termux starten")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            copyToClipboard(context, "Termux FRPC Befehl", termuxCmd)
                                            onMessage("Termux-Befehl kopiert")
                                        },
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Befehl")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Tunnel Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Aktive Tunnel (${state.tunnels.size})", style = MaterialTheme.typography.titleLarge)
                    FilledTonalButton(
                        onClick = {
                            editingTunnel = null
                            showTunnelDialog = true
                        },
                        modifier = Modifier.testTag("add_frpc_tunnel_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tunnel")
                    }
                }
            }

            if (state.tunnels.isEmpty()) {
                item {
                    PanelCard {
                        Text(
                            text = "Noch keine FRPC-Tunnel vorhanden",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Lege einen Tunnel an, um einen lokalen Port (z. B. Minecraft 25565) über deinen FRP-Server öffentlich erreichbar zu machen.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(state.tunnels, key = { it.id }) { tunnel ->
                    PanelCard(
                        onClick = {
                            editingTunnel = tunnel
                            showTunnelDialog = true
                        },
                        modifier = Modifier.testTag("frpc_tunnel_card_${tunnel.id}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    Icons.Rounded.Hub,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = tunnel.proxyName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TunnelStatusPill(tunnel.tunnelStatus)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${tunnel.localIp}:${tunnel.localPort} (${tunnel.protocol.uppercase()}) → ${tunnel.serverAddr.ifBlank { "Relay fehlt" }}:${tunnel.remotePort}",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CopyableAddressRow(
                            label = "ÖFFENTLICH",
                            address = tunnel.publicAddress,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            onCopy = {
                                copyToClipboard(context, "FRPC Public", tunnel.publicAddress)
                                onMessage("Kopiert: ${tunnel.publicAddress}")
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
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { onProbeTunnel(tunnel.id) }) {
                                Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Prüfen")
                            }
                            IconButton(
                                onClick = {
                                    shareTextContent(
                                        context,
                                        "frpc.toml — ${tunnel.proxyName}",
                                        FrpcConfigEngine.generateTomlForTunnel(tunnel),
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "Tunnel teilen", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteTunnel(tunnel) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Tunnel löschen",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Global frpc.toml Live Editor & Export
            item {
                PanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("frpc.toml", style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFamily)
                            Text(
                                text = "TOML v0.5x / v0.6x Konfiguration",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showTomlEditor = !showTomlEditor }) {
                            Text(if (showTomlEditor) "Vorschau" else "Bearbeiten")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (showTomlEditor) {
                        OutlinedTextField(
                            value = editableToml,
                            onValueChange = { editableToml = it },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                            minLines = 8,
                            maxLines = 18,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                onSaveGlobalToml(editableToml)
                                showTomlEditor = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("frpc.toml speichern")
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = state.globalTomlPreview,
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "frpc.toml", editableToml)
                                onMessage("frpc.toml kopiert")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kopieren")
                        }
                        FilledTonalButton(
                            onClick = { shareTextContent(context, "frpc.toml Export", editableToml) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export")
                        }
                    }
                }
            }

            // Optional local FRPC admin API check
            if (state.globalFrpcConfig.adminEnabled) {
                item {
                    PanelCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Lokale Admin-API", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onPollAdminApi) {
                                Text("Abfragen")
                            }
                        }
                        Text(
                            text = "http://${state.globalFrpcConfig.adminAddr}:${state.globalFrpcConfig.adminPort}/api/status",
                            fontFamily = JetBrainsMonoFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        state.adminApiStatus?.let { statusText ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = statusText.take(400),
                                fontFamily = JetBrainsMonoFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }

    if (showTunnelDialog) {
        TunnelEditDialog(
            initial = editingTunnel,
            defaultAddr = state.globalFrpcConfig.serverAddr,
            defaultPort = state.globalFrpcConfig.serverPort,
            defaultToken = state.globalFrpcConfig.authToken,
            defaultTls = state.globalFrpcConfig.tlsEnabled,
            defaultTransport = state.globalFrpcConfig.transportProtocol,
            onDismiss = { showTunnelDialog = false },
            onSave = {
                onAddOrUpdateTunnel(it)
                showTunnelDialog = false
            },
        )
    }
}

@Composable
private fun TunnelEditDialog(
    initial: FrpcTunnelEntity?,
    defaultAddr: String,
    defaultPort: Int,
    defaultToken: String,
    defaultTls: Boolean,
    defaultTransport: String,
    onDismiss: () -> Unit,
    onSave: (FrpcTunnelEntity) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.proxyName ?: "minecraft_public") }
    var protocol by remember { mutableStateOf(initial?.protocol ?: "tcp") }
    var localIp by remember { mutableStateOf(initial?.localIp ?: "127.0.0.1") }
    var localPort by remember { mutableStateOf((initial?.localPort ?: 25565).toString()) }
    var remotePort by remember { mutableStateOf((initial?.remotePort ?: 25565).toString()) }
    var serverAddr by remember { mutableStateOf(initial?.serverAddr ?: defaultAddr) }
    var serverPort by remember { mutableStateOf((initial?.serverPort ?: defaultPort).toString()) }
    var token by remember { mutableStateOf(initial?.authToken ?: defaultToken) }
    var tls by remember { mutableStateOf(initial?.tlsEnabled ?: defaultTls) }
    var transport by remember { mutableStateOf(initial?.transportProtocol ?: defaultTransport) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Neuer FRPC-Tunnel" else "Tunnel bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Proxy-Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = serverAddr,
                    onValueChange = { serverAddr = it },
                    label = { Text("FRP-Server Adresse") },
                    placeholder = { Text("frp.deinedomain.de") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        label = { Text("Extern Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = localIp,
                        onValueChange = { localIp = it },
                        label = { Text("Lokale IP") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f),
                    )
                    OutlinedTextField(
                        value = localPort,
                        onValueChange = { localPort = it.filter(Char::isDigit).take(5) },
                        label = { Text("Lokal Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Auth-Token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = protocol == "tcp", onClick = { protocol = "tcp" }, label = { Text("TCP") })
                    FilterChip(selected = protocol == "udp", onClick = { protocol = "udp" }, label = { Text("UDP") })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("TLS aktivieren", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = tls, onCheckedChange = { tls = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        FrpcTunnelEntity(
                            id = initial?.id ?: 0L,
                            serverId = initial?.serverId,
                            proxyName = name,
                            protocol = protocol,
                            localIp = localIp,
                            localPort = localPort.toIntOrNull() ?: 25565,
                            remotePort = remotePort.toIntOrNull() ?: 25565,
                            serverAddr = serverAddr,
                            serverPort = serverPort.toIntOrNull() ?: 7000,
                            authToken = token,
                            tlsEnabled = tls,
                            transportProtocol = transport,
                            enabled = initial?.enabled ?: true,
                            status = initial?.status ?: TunnelStatus.CONFIG_ONLY.name,
                        )
                    )
                },
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        },
    )
}
