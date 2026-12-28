package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.GameType
import com.example.data.model.ServerVersionCatalog
import com.example.ui.components.GameTypeIconTile
import com.example.ui.components.PanelCard
import com.example.ui.components.SelectionDropdownField
import com.example.ui.components.gameAccentColor
import kotlin.math.roundToInt

@Composable
fun CreateServerScreen(
    deviceTotalRamMb: Long,
    globalFrpcConfig: FrpcGlobalConfig,
    onBack: () -> Unit,
    onCreate: (
        name: String,
        gameType: GameType,
        version: String,
        localPort: Int,
        protocol: String,
        ramMb: Int,
        maxPlayers: Int,
        motd: String,
        startupCommand: String,
        enableFrpc: Boolean,
        frpcServerAddr: String,
        frpcServerPort: Int,
        frpcRemotePort: Int,
        frpcAuthToken: String,
        frpcTls: Boolean,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val maxAllocRam = (deviceTotalRamMb.takeIf { it > 1024 } ?: 4096L).coerceAtMost(8192L).toFloat()

    var selectedType by remember { mutableStateOf(GameType.MINECRAFT_JAVA) }
    var serverName by remember { mutableStateOf("Survival Welt") }
    var selectedEngine by remember { mutableStateOf(ServerVersionCatalog.enginesFor(GameType.MINECRAFT_JAVA).first()) }
    var selectedVersion by remember {
        mutableStateOf(
            ServerVersionCatalog.versionsFor(
                GameType.MINECRAFT_JAVA,
                ServerVersionCatalog.enginesFor(GameType.MINECRAFT_JAVA).first(),
            ).first()
        )
    }
    var localPortText by remember { mutableStateOf(GameType.MINECRAFT_JAVA.defaultPort.toString()) }
    var protocol by remember { mutableStateOf(GameType.MINECRAFT_JAVA.defaultProtocol) }
    var maxPlayersText by remember { mutableStateOf("20") }
    var motd by remember { mutableStateOf("Mein Android Minecraft Server") }
    var ramSlider by remember { mutableFloatStateOf(GameType.MINECRAFT_JAVA.defaultRamMb.toFloat().coerceAtMost(maxAllocRam)) }
    var startupCmd by remember { mutableStateOf("") }

    var enableFrpc by remember { mutableStateOf(true) }
    var frpcAddr by remember { mutableStateOf(globalFrpcConfig.serverAddr) }
    var frpcPortText by remember { mutableStateOf(globalFrpcConfig.serverPort.toString()) }
    var frpcRemotePortText by remember { mutableStateOf(GameType.MINECRAFT_JAVA.defaultPort.toString()) }
    var frpcToken by remember { mutableStateOf(globalFrpcConfig.authToken) }
    var frpcTls by remember { mutableStateOf(globalFrpcConfig.tlsEnabled) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Zurück")
                    }
                    Column {
                        Text(
                            text = "Neuer Gameserver",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(
                            text = "Vorlage wählen und lokal konfigurieren",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Game Template Selector
            item {
                Text("Spieltyp", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(GameType.entries) { type ->
                        val selected = selectedType == type
                        val accent = gameAccentColor(type)
                        Surface(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    selectedType = type
                                    val newEngine = ServerVersionCatalog.enginesFor(type).first()
                                    selectedEngine = newEngine
                                    selectedVersion = ServerVersionCatalog.versionsFor(type, newEngine).first()
                                    localPortText = type.defaultPort.toString()
                                    frpcRemotePortText = type.defaultPort.toString()
                                    protocol = type.defaultProtocol
                                    ramSlider = type.defaultRamMb.toFloat().coerceAtMost(maxAllocRam)
                                    serverName = when (type) {
                                        GameType.MINECRAFT_JAVA -> "Survival Welt"
                                        GameType.MINECRAFT_BEDROCK -> "Bedrock Realm"
                                        GameType.TERRARIA -> "Terraria Abend"
                                        GameType.VALHEIM -> "Valheim Clan"
                                        GameType.CUSTOM -> "Custom Gameserver"
                                    }
                                }
                                .testTag("template_${type.name.lowercase()}"),
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                GameTypeIconTile(type)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = type.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Port ${type.defaultPort}/${type.defaultProtocol.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Core Config
            item {
                PanelCard {
                    Text("Grundkonfiguration", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = serverName,
                        onValueChange = { serverName = it },
                        label = { Text("Servername") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_server_name_input"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val engineOptions = remember(selectedType) {
                        ServerVersionCatalog.enginesFor(selectedType)
                    }
                    val versionOptions = remember(selectedType, selectedEngine) {
                        ServerVersionCatalog.versionsFor(selectedType, selectedEngine)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelectionDropdownField(
                            label = "Engine",
                            selectedValue = selectedEngine,
                            options = engineOptions,
                            onSelected = { newEngine ->
                                selectedEngine = newEngine
                                val nextVersions = ServerVersionCatalog.versionsFor(selectedType, newEngine)
                                if (selectedVersion !in nextVersions) {
                                    selectedVersion = nextVersions.first()
                                }
                            },
                            modifier = Modifier
                                .weight(1.15f)
                                .testTag("create_engine_dropdown"),
                        )
                        SelectionDropdownField(
                            label = "Version",
                            selectedValue = selectedVersion,
                            options = versionOptions,
                            onSelected = { selectedVersion = it },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("create_version_dropdown"),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = maxPlayersText,
                        onValueChange = { maxPlayersText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Max. Spieler") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = localPortText,
                            onValueChange = { localPortText = it.filter(Char::isDigit).take(5) },
                            label = { Text("Lokaler Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = protocol == "tcp",
                                onClick = { protocol = "tcp" },
                                label = { Text("TCP") },
                            )
                            FilterChip(
                                selected = protocol == "udp",
                                onClick = { protocol = "udp" },
                                label = { Text("UDP") },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = motd,
                        onValueChange = { motd = it },
                        label = { Text("MOTD / Beschreibung") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("RAM-Zuweisung", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${(ramSlider.roundToInt() / 128) * 128} MB",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        value = ramSlider,
                        onValueChange = { ramSlider = it },
                        valueRange = 256f..maxAllocRam.coerceAtLeast(1024f),
                    )
                    Text(
                        text = selectedType.runtimeHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = startupCmd,
                        onValueChange = { startupCmd = it },
                        label = { Text("Startbefehl (optional, lokaler Pfad)") },
                        placeholder = { Text("/data/data/com.termux/files/usr/bin/java ...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // FRPC Reverse Proxy Integration Card
            item {
                PanelCard(
                    borderColor = if (enableFrpc) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                ) {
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
                            Icon(
                                Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Column {
                                Text(
                                    text = "FRPC-Tunnel aktivieren",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Server von außen erreichbar machen",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(
                            checked = enableFrpc,
                            onCheckedChange = { enableFrpc = it },
                            modifier = Modifier.testTag("create_frpc_switch"),
                        )
                    }

                    if (enableFrpc) {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = frpcAddr,
                            onValueChange = { frpcAddr = it },
                            label = { Text("FRP-Server Host / IP") },
                            placeholder = { Text("frp.deinedomain.de") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = frpcPortText,
                                onValueChange = { frpcPortText = it.filter(Char::isDigit).take(5) },
                                label = { Text("FRP Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = frpcRemotePortText,
                                onValueChange = { frpcRemotePortText = it.filter(Char::isDigit).take(5) },
                                label = { Text("Öffentl. Port") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = frpcToken,
                            onValueChange = { frpcToken = it },
                            label = { Text("Auth-Token (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("TLS-Verschlüsselung", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = frpcTls, onCheckedChange = { frpcTls = it })
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val ramMb = ((ramSlider.roundToInt() / 128) * 128).coerceAtLeast(256)
                        onCreate(
                            serverName,
                            selectedType,
                            ServerVersionCatalog.formatCombined(selectedVersion, selectedEngine),
                            localPortText.toIntOrNull() ?: selectedType.defaultPort,
                            protocol,
                            ramMb,
                            maxPlayersText.toIntOrNull() ?: 20,
                            motd,
                            startupCmd,
                            enableFrpc,
                            frpcAddr,
                            frpcPortText.toIntOrNull() ?: 7000,
                            frpcRemotePortText.toIntOrNull() ?: selectedType.defaultPort,
                            frpcToken,
                            frpcTls,
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_create_server_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Gameserver erstellen")
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
