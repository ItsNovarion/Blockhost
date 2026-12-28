package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class GameType(
    val displayName: String,
    val shortCode: String,
    val defaultPort: Int,
    val defaultProtocol: String,
    val defaultVersion: String,
    val defaultRamMb: Int,
    val configFileName: String,
    val runtimeHint: String,
) {
    MINECRAFT_JAVA(
        displayName = "Minecraft Java",
        shortCode = "MCJ",
        defaultPort = 25565,
        defaultProtocol = "tcp",
        defaultVersion = "1.21.4 (Paper)",
        defaultRamMb = 1536,
        configFileName = "server.properties",
        runtimeHint = "Benötigt Java 21 (z. B. via Termux openjdk-21)",
    ),
    MINECRAFT_BEDROCK(
        displayName = "Minecraft Bedrock",
        shortCode = "MCB",
        defaultPort = 19132,
        defaultProtocol = "udp",
        defaultVersion = "1.21.50 (Nukkit)",
        defaultRamMb = 1024,
        configFileName = "server.properties",
        runtimeHint = "Unterstützt PocketMine-MP / Nukkit (UDP Port)",
    ),
    TERRARIA(
        displayName = "Terraria",
        shortCode = "TER",
        defaultPort = 7777,
        defaultProtocol = "tcp",
        defaultVersion = "1.4.4.9 (TShock)",
        defaultRamMb = 768,
        configFileName = "serverconfig.txt",
        runtimeHint = "Benötigt .NET / Mono Runtime in Termux/proot",
    ),
    VALHEIM(
        displayName = "Valheim",
        shortCode = "VAL",
        defaultPort = 2456,
        defaultProtocol = "udp",
        defaultVersion = "0.219.16",
        defaultRamMb = 2048,
        configFileName = "server_args.cfg",
        runtimeHint = "Dedicated Server (UDP 2456–2457)",
    ),
    CUSTOM(
        displayName = "Benutzerdefiniert",
        shortCode = "SRV",
        defaultPort = 8080,
        defaultProtocol = "tcp",
        defaultVersion = "Custom",
        defaultRamMb = 512,
        configFileName = "server.cfg",
        runtimeHint = "Beliebiger lokaler TCP/UDP-Gameserver",
    );

    companion object {
        fun fromName(value: String): GameType =
            entries.firstOrNull { it.name == value } ?: CUSTOM
    }
}

enum class ServerStatus(val label: String) {
    STOPPED("Gestoppt"),
    STARTING("Startet…"),
    ONLINE("Online"),
    STOPPING("Stoppt…"),
    ERROR("Fehler");

    companion object {
        fun fromName(value: String): ServerStatus =
            entries.firstOrNull { it.name == value } ?: STOPPED
    }
}

enum class TunnelProtocol(val value: String, val label: String) {
    TCP("tcp", "TCP"),
    UDP("udp", "UDP");

    companion object {
        fun fromValue(value: String): TunnelProtocol =
            entries.firstOrNull { it.value.equals(value, ignoreCase = true) } ?: TCP
    }
}

enum class TransportProtocol(val value: String, val label: String) {
    TCP("tcp", "TCP"),
    KCP("kcp", "KCP (UDP)"),
    QUIC("quic", "QUIC");

    companion object {
        fun fromValue(value: String): TransportProtocol =
            entries.firstOrNull { it.value.equals(value, ignoreCase = true) } ?: TCP
    }
}

enum class TunnelStatus(val label: String) {
    INACTIVE("Inaktiv"),
    CONNECTING("Verbindet…"),
    ACTIVE("Verbunden"),
    REACHABLE("Relay erreichbar"),
    CONFIG_ONLY("Bereit (Config)"),
    ERROR("Nicht erreichbar");

    companion object {
        fun fromName(value: String): TunnelStatus =
            entries.firstOrNull { it.name == value } ?: INACTIVE
    }
}

enum class LogLevel(val tag: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERR"),
    OK("OK"),
    CMD("CMD");

    companion object {
        fun fromName(value: String): LogLevel =
            entries.firstOrNull { it.name == value } ?: INFO
    }
}

@Entity(tableName = "game_servers")
data class GameServerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val gameType: String,
    val version: String,
    val localPort: Int,
    val protocol: String,
    val maxPlayers: Int = 20,
    val motd: String = "BlockHost Android Server",
    val ramMb: Int = 1024,
    val gamemode: String = "survival",
    val difficulty: String = "normal",
    val pvpEnabled: Boolean = true,
    val onlineMode: Boolean = true,
    val autoRestart: Boolean = false,
    val frpcEnabled: Boolean = false,
    val startupCommand: String = "",
    val workDirPath: String = "",
    val status: String = ServerStatus.STOPPED.name,
    val lastStartedAt: Long = 0L,
    val lastLatencyMs: Int = -1,
    val localSocketReachable: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val type: GameType get() = GameType.fromName(gameType)
    val serverStatus: ServerStatus get() = ServerStatus.fromName(status)
}

@Entity(tableName = "frpc_tunnels")
data class FrpcTunnelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val serverId: Long? = null,
    val proxyName: String,
    val protocol: String = "tcp",
    val localIp: String = "127.0.0.1",
    val localPort: Int,
    val remotePort: Int,
    val serverAddr: String,
    val serverPort: Int = 7000,
    val authToken: String = "",
    val tlsEnabled: Boolean = true,
    val transportProtocol: String = "tcp",
    val enabled: Boolean = true,
    val status: String = TunnelStatus.CONFIG_ONLY.name,
    val lastLatencyMs: Int = -1,
    val lastCheckedAt: Long = 0L,
    val lastMessage: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    val publicAddress: String
        get() = if (serverAddr.isBlank()) "Nicht konfiguriert" else "$serverAddr:$remotePort"
    val tunnelStatus: TunnelStatus get() = TunnelStatus.fromName(status)
    val proto: TunnelProtocol get() = TunnelProtocol.fromValue(protocol)
    val transport: TransportProtocol get() = TransportProtocol.fromValue(transportProtocol)
}

@Entity(tableName = "server_logs")
data class ServerLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val serverId: Long,
    val level: String,
    val source: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
) {
    val logLevel: LogLevel get() = LogLevel.fromName(level)
}

data class DeviceTelemetry(
    val totalRamMb: Long = 0L,
    val usedRamMb: Long = 0L,
    val availableRamMb: Long = 0L,
    val totalStorageGb: Float = 0f,
    val freeStorageGb: Float = 0f,
    val lanIp: String = "Nicht verbunden",
    val networkInterfaces: List<NetworkInterfaceInfo> = emptyList(),
    val batteryPercent: Int = 0,
    val batteryTempC: Float = 0f,
    val isCharging: Boolean = false,
    val cpuAbi: String = "",
    val cpuCores: Int = 0,
    val deviceModel: String = "",
    val androidVersion: String = "",
    val appFilesPath: String = "",
) {
    val ramUsageFraction: Float
        get() = if (totalRamMb > 0L) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f
    val storageUsageFraction: Float
        get() = if (totalStorageGb > 0f) ((totalStorageGb - freeStorageGb) / totalStorageGb).coerceIn(0f, 1f) else 0f
}

data class NetworkInterfaceInfo(
    val name: String,
    val address: String,
    val isLoopback: Boolean,
)

data class PortProbeResult(
    val host: String,
    val port: Int,
    val reachable: Boolean,
    val latencyMs: Int,
    val message: String,
    val checkedAt: Long = System.currentTimeMillis(),
)

data class FrpcGlobalConfig(
    val serverAddr: String = "",
    val serverPort: Int = 7000,
    val authToken: String = "",
    val tlsEnabled: Boolean = true,
    val transportProtocol: String = "tcp",
    val adminEnabled: Boolean = false,
    val adminAddr: String = "127.0.0.1",
    val adminPort: Int = 7400,
    val customBinaryPath: String = "",
    val darkTheme: Boolean = true,
)

data class RuntimeCheckResult(
    val frpcBinaryPath: String? = null,
    val frpcBinaryFound: Boolean = false,
    val frpcVersionText: String = "Nicht gefunden",
    val javaAvailable: Boolean = false,
    val nativeLibDir: String = "",
    val abi: String = "",
)

data class LocalFileInfo(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val absolutePath: String,
)
