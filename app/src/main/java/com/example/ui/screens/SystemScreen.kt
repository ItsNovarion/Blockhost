package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.TransportProtocol
import com.example.ui.components.MetricBarItem
import com.example.ui.components.PanelCard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.MainUiState

@Composable
fun SystemScreen(
    state: MainUiState,
    onSaveGlobalFrpc: (FrpcGlobalConfig) -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onStopAllServers: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tel = state.telemetry
    val cfg = state.globalFrpcConfig

    var serverAddr by remember(cfg.serverAddr) { mutableStateOf(cfg.serverAddr) }
    var serverPort by remember(cfg.serverPort) { mutableStateOf(cfg.serverPort.toString()) }
    var authToken by remember(cfg.authToken) { mutableStateOf(cfg.authToken) }
    var transport by remember(cfg.transportProtocol) { mutableStateOf(cfg.transportProtocol) }
    var tlsEnabled by remember(cfg.tlsEnabled) { mutableStateOf(cfg.tlsEnabled) }
    var adminEnabled by remember(cfg.adminEnabled) { mutableStateOf(cfg.adminEnabled) }
    var adminPort by remember(cfg.adminPort) { mutableStateOf(cfg.adminPort.toString()) }
    var customBinaryPath by remember(cfg.customBinaryPath) { mutableStateOf(cfg.customBinaryPath) }

    var hasNotifPerm by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        onMessage(
            if (granted) "Benachrichtigungen erlaubt" else "Hintergrund-Benachrichtigungen deaktiviert"
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("System & Einstellungen", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "${tel.deviceModel} • ${tel.androidVersion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onRefreshDiagnostics) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Aktualisieren")
                    }
                }
            }

            // Hardware Diagnostics
            item {
                PanelCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.DeveloperBoard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Geräte-Diagnose", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    MetricBarItem(
                        label = "RAM (Verfügbar: ${tel.availableRamMb} MB)",
                        valueText = "${tel.usedRamMb} / ${tel.totalRamMb} MB",
                        fraction = tel.ramUsageFraction,
                        accentColor = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MetricBarItem(
                        label = "Speicher (${"%.1f".format(tel.totalStorageGb)} GB gesamt)",
                        valueText = "${"%.1f".format(tel.freeStorageGb)} GB frei",
                        fraction = tel.storageUsageFraction,
                        accentColor = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    InfoRow("CPU-Architektur", "${tel.cpuAbi} (${tel.cpuCores} Kerne)")
                    InfoRow("Akku & Temperatur", "${tel.batteryPercent}% • ${"%.1f".format(tel.batteryTempC)} °C" + if (tel.isCharging) " (Lädt)" else "")
                    InfoRow("FRPC-Binary", if (state.runtimeCheck.frpcBinaryFound) "Vorhanden" else "Nicht gebündelt")
                    InfoRow("Java (Termux)", if (state.runtimeCheck.javaAvailable) "Erkannt" else "Nicht erkannt")
                }
            }

            // Network interfaces
            item {
                PanelCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Lan, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Netzwerk-Schnittstellen", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (tel.networkInterfaces.isEmpty()) {
                        Text(
                            text = "Keine aktiven IPv4-Schnittstellen gefunden.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        tel.networkInterfaces.forEach { iface ->
                            InfoRow(iface.name, iface.address)
                        }
                    }
                }
            }

            // Global FRPC defaults
            item {
                PanelCard {
                    Text("Standard FRPC-Server", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Wird automatisch für neue Gameserver und die globale frpc.toml genutzt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = serverAddr,
                        onValueChange = { serverAddr = it },
                        label = { Text("FRP-Server Adresse") },
                        placeholder = { Text("frp.deinedomain.de") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_frpc_addr_input"),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = serverPort,
                            onValueChange = { serverPort = it.filter(Char::isDigit).take(5) },
                            label = { Text("Server-Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = adminPort,
                            onValueChange = { adminPort = it.filter(Char::isDigit).take(5) },
                            label = { Text("Admin-Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = authToken,
                        onValueChange = { authToken = it },
                        label = { Text("Auth-Token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customBinaryPath,
                        onValueChange = { customBinaryPath = it },
                        label = { Text("Eigener frpc-Pfad (optional)") },
                        placeholder = { Text("/data/data/com.termux/files/usr/bin/frpc") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Transportprotokoll", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransportProtocol.entries.forEach { tp ->
                            FilterChip(
                                selected = transport == tp.value,
                                onClick = { transport = tp.value },
                                label = { Text(tp.label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("TLS-Verschlüsselung", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = tlsEnabled, onCheckedChange = { tlsEnabled = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Lokale Admin-API (webServer)", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = adminEnabled, onCheckedChange = { adminEnabled = it })
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveGlobalFrpc(
                                cfg.copy(
                                    serverAddr = serverAddr,
                                    serverPort = serverPort.toIntOrNull() ?: 7000,
                                    authToken = authToken,
                                    transportProtocol = transport,
                                    tlsEnabled = tlsEnabled,
                                    adminEnabled = adminEnabled,
                                    adminPort = adminPort.toIntOrNull() ?: 7400,
                                    customBinaryPath = customBinaryPath,
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_save_frpc_button"),
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("FRPC-Standards speichern")
                    }
                }
            }

            // App settings & Foreground service notification permission
            item {
                PanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Dunkles Design", style = MaterialTheme.typography.bodyLarge)
                        }
                        Switch(checked = cfg.darkTheme, onCheckedChange = onToggleDarkTheme)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Column {
                                    Text("Hintergrund-Benachrichtigung", style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        text = if (hasNotifPerm) "Aktiviert" else "Erforderlich für Dienst-Status",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            if (!hasNotifPerm) {
                                OutlinedButton(
                                    onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                ) {
                                    Text("Erlauben")
                                }
                            }
                        }
                    }
                }
            }

            // Emergency stop all
            if (state.onlineCount > 0 || state.frpcProcessRunning) {
                item {
                    OutlinedButton(
                        onClick = onStopAllServers,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Alle laufenden Server & FRPC stoppen")
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFamily,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
