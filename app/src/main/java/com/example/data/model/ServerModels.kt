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

object ServerVersionCatalog {
    fun enginesFor(type: GameType): List<String> = when (type) {
        GameType.MINECRAFT_JAVA -> listOf(
            "Paper",
            "Purpur",
            "Fabric",
            "Forge",
            "NeoForge",
            "Vanilla",
            "Spigot",
            "Velocity (Proxy)",
        )
        GameType.MINECRAFT_BEDROCK -> listOf(
            "Nukkit",
            "PocketMine-MP",
            "Bedrock Dedicated",
            "PowerNukkitX",
        )
        GameType.TERRARIA -> listOf(
            "TShock",
            "Vanilla",
            "tModLoader",
        )
        GameType.VALHEIM -> listOf(
            "Valheim Dedicated",
            "BepInEx",
            "Valheim Plus",
        )
        GameType.CUSTOM -> listOf(
            "Custom Binary",
            "Node.js",
            "Python",
            "Java JAR",
            "Shell Script",
        )
    }

    fun versionsFor(type: GameType, engine: String): List<String> = when (type) {
        GameType.MINECRAFT_JAVA -> when (engine) {
            "Velocity (Proxy)" -> listOf("3.4.0", "3.3.0", "3.2.0")
            "NeoForge" -> listOf("1.21.4", "1.21.3", "1.21.1", "1.20.6", "1.20.4")
            "Fabric" -> listOf("1.21.4", "1.21.3", "1.21.1", "1.20.6", "1.20.4", "1.20.1", "1.19.4", "1.18.2")
            "Forge" -> listOf("1.21.4", "1.21.1", "1.20.4", "1.20.1", "1.19.2", "1.18.2", "1.16.5", "1.12.2")
            "Spigot" -> listOf("1.21.4", "1.21.1", "1.20.4", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.8")
            "Purpur" -> listOf("1.21.4", "1.21.3", "1.21.1", "1.20.6", "1.20.4", "1.19.4", "1.18.2")
            "Vanilla" -> listOf("1.21.4", "1.21.3", "1.21.1", "1.20.6", "1.20.4", "1.20.1", "1.19.4", "1.18.2", "1.16.5", "1.12.2", "1.8.8")
            else -> listOf("1.21.4", "1.21.3", "1.21.1", "1.20.6", "1.20.4", "1.20.1", "1.19.4", "1.18.2", "1.16.5", "1.12.2")
        }
        GameType.MINECRAFT_BEDROCK -> when (engine) {
            "PocketMine-MP" -> listOf("5.24.0", "5.22.0", "5.19.0", "5.14.0")
            "PowerNukkitX" -> listOf("1.21.50", "1.21.40", "1.21.20", "1.20.80")
            else -> listOf("1.21.50", "1.21.44", "1.21.30", "1.21.20", "1.21.0", "1.20.80", "1.20.60")
        }
        GameType.TERRARIA -> when (engine) {
            "TShock" -> listOf("5.2.4 (1.4.4.9)", "5.2.1 (1.4.4.9)", "5.1.3 (1.4.4.9)", "4.5.18 (1.4.3.6)")
            "tModLoader" -> listOf("2024.11", "2024.08", "2023.11")
            else -> listOf("1.4.4.9", "1.4.4.5", "1.4.3.6", "1.3.5.3")
        }
        GameType.VALHEIM -> listOf("0.219.16", "0.218.21", "0.217.46", "0.217.38")
        GameType.CUSTOM -> listOf("Latest", "LTS", "Stable", "v1.0")
    }

    fun formatCombined(version: String, engine: String): String = "$version ($engine)"

    fun parseEngineAndVersion(type: GameType, raw: String): Pair<String, String> {
        val engines = enginesFor(type)
        val parsedEngine = raw.substringAfterLast('(', "")
            .removeSuffix(")")
            .trim()
            .takeIf { it in engines } ?: engines.first()
        val versions = versionsFor(type, parsedEngine)
        val rawVersion = raw.substringBeforeLast(" (").trim()
        val parsedVersion = versions.firstOrNull { it == rawVersion } ?: versions.first()
        return parsedEngine to parsedVersion
    }
}

enum class ServerStatus(val label: String) {
    STOPPED("Gestoppt"),
    STARTING("Startet…"),
    WAITING("Wartet"),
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
