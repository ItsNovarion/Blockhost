package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GameServerEntity
import com.example.data.model.LogLevel
import com.example.data.model.ServerStatus
import com.example.ui.components.BundledImage
import com.example.ui.components.GameTypeIconTile
import com.example.ui.components.MetricBarItem
import com.example.ui.components.PanelCard
import com.example.ui.components.StatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    state: MainUiState,
    onCreateServer: () -> Unit,
    onOpenServer: (Long) -> Unit,
    onToggleServer: (GameServerEntity) -> Unit,
    onOpenFrpc: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tel = state.telemetry

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero Banner
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    ) {
                        BundledImage(
                            resId = R.drawable.img_hero_server_ops,
                            contentDescription = "BlockHost Server Übersicht",
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Color(0xF00B0F14),
                                            Color(0xB80B0F14),
                                            Color(0x330B0F14),
                                        )
                                    )
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (state.onlineCount > 0) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
                                    },
                                ) {
                                    Text(
                                        text = if (state.onlineCount > 0) {
                                            "${state.onlineCount} SERVER AKTIV"
                                        } else {
                                            "BEREIT ZUM HOSTEN"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.onlineCount > 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.secondary
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = "BlockHost",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = Color(0xFFEDF2F7),
                                )
                                Text(
                                    text = "Lokale Gameserver & FRPC-Tunnel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF94A3B8),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = onCreateServer,
                                        modifier = Modifier.testTag("hero_create_server_button"),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Server erstellen")
                                    }
                                    FilledTonalButton(
                                        onClick = onOpenFrpc,
                                        modifier = Modifier.testTag("hero_open_frpc_button"),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f),
                                            contentColor = MaterialTheme.colorScheme.secondary,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Hub,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("FRPC")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live KPI row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuickStatCard(
                        icon = Icons.Rounded.Dns,
                        label = "Server",
                        value = "${state.onlineCount} / ${state.servers.size}",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    QuickStatCard(
                        icon = Icons.Rounded.Hub,
                        label = "FRPC-Tunnel",
                        value = "${state.enabledTunnelsCount}",
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onOpenFrpc),
                    )
                    QuickStatCard(
                        icon = Icons.Rounded.Lan,
                        label = "LAN-IP",
                        value = tel.lanIp.take(15),
                        accent = MaterialTheme.colorScheme.tertiary,
                        monoValue = true,
                        modifier = Modifier
                            .weight(1.25f)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                if (tel.lanIp.contains(".")) {
                                    copyToClipboard(context, "LAN-IP", tel.lanIp)
                                    onCopyMessage("LAN-IP kopiert: ${tel.lanIp}")
                                }
                            },
                    )
                }
            }

            // Real Device Telemetry Panel
            item {
                PanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Geräte-Ressourcen",
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Thermostat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${"%.1f".format(tel.batteryTempC)} °C • ${tel.batteryPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    MetricBarItem(
                        label = "Arbeitsspeicher (RAM)",
                        valueText = "${tel.usedRamMb} / ${tel.totalRamMb} MB",
                        fraction = tel.ramUsageFraction,
                        accentColor = if (tel.ramUsageFraction > 0.85f) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MetricBarItem(
                        label = "Interner Speicher",
                        valueText = "${"%.1f".format(tel.freeStorageGb)} GB frei",
                        fraction = tel.storageUsageFraction,
                        accentColor = MaterialTheme.colorScheme.secondary,
                    )
                }
            }

            // Servers section header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Deine Gameserver",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = "${state.servers.size} konfiguriert",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.servers.isEmpty()) {
                item {
                    PanelCard(onClick = onCreateServer) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            BundledImage(
                                resId = R.drawable.img_empty_servers,
                                contentDescription = "Ersten Server anlegen",
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Noch kein Server angelegt",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Tippe hier, um Minecraft Java, Bedrock, Terraria oder einen eigenen Server einzurichten.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                items(state.servers.take(4), key = { it.id }) { server ->
                    val boundTunnel = state.tunnels.firstOrNull { it.serverId == server.id }
                    val isOnline = server.serverStatus == ServerStatus.ONLINE || server.serverStatus == ServerStatus.WAITING
                    PanelCard(
                        onClick = { onOpenServer(server.id) },
                        modifier = Modifier.testTag("dashboard_server_card_${server.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            GameTypeIconTile(server.type)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = server.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Port ${server.localPort}/${server.protocol.uppercase()}" +
                                        (boundTunnel?.let { " • FRPC :${it.remotePort}" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (boundTunnel != null) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StatusPill(server.serverStatus)
                            IconButton(
                                onClick = { onToggleServer(server) },
                                modifier = Modifier.testTag("dashboard_toggle_server_${server.id}"),
                            ) {
                                Icon(
                                    imageVector = if (isOnline) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isOnline) "Server stoppen" else "Server starten",
                                    tint = if (isOnline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Recent Activity Logs
            if (state.recentLogs.isNotEmpty()) {
                item {
                    Text(
                        text = "Letzte Aktivitäten",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                item {
                    val fmt = SimpleDateFormat("HH:mm:ss", Locale.GERMAN)
                    PanelCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ) {
                        state.recentLogs.take(6).forEachIndexed { idx, log ->
                            val levelColor = when (log.logLevel) {
                                LogLevel.OK -> MaterialTheme.colorScheme.primary
                                LogLevel.WARN -> MaterialTheme.colorScheme.tertiary
                                LogLevel.ERROR -> MaterialTheme.colorScheme.error
                                LogLevel.CMD -> MaterialTheme.colorScheme.secondary
                                LogLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = fmt.format(Date(log.timestamp)),
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                )
                                Text(
                                    text = "[${log.source}]",
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = levelColor,
                                )
                                Text(
                                    text = log.message,
                                    fontFamily = JetBrainsMonoFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (idx < state.recentLogs.take(6).lastIndex) {
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun QuickStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    monoValue: Boolean = false,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = if (monoValue) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
