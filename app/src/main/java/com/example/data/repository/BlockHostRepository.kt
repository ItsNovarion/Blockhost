package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.db.FrpcTunnelDao
import com.example.data.db.GameServerDao
import com.example.data.db.ServerLogDao
import com.example.data.model.DeviceTelemetry
import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.GameServerEntity
import com.example.data.model.GameType
import com.example.data.model.LocalFileInfo
import com.example.data.model.LogLevel
import com.example.data.model.PortProbeResult
import com.example.data.model.RuntimeCheckResult
import com.example.data.model.ServerLogEntity
import com.example.data.model.ServerStatus
import com.example.data.model.TunnelStatus
import com.example.data.preferences.FrpcSettingsStore
import com.example.engine.DeviceTelemetryReader
import com.example.engine.FrpcConfigEngine
import com.example.engine.LocalServerEngine
import com.example.engine.ServerWorkspaceManager
import com.example.service.ServerHostService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first

class BlockHostRepository(
    private val context: Context,
    private val serverDao: GameServerDao,
    private val tunnelDao: FrpcTunnelDao,
    private val logDao: ServerLogDao,
    private val settingsStore: FrpcSettingsStore,
    private val workspaceManager: ServerWorkspaceManager,
    private val telemetryReader: DeviceTelemetryReader,
    private val serverEngine: LocalServerEngine,
) {
    val servers: Flow<List<GameServerEntity>> = serverDao.observeAllServers()
    val tunnels: Flow<List<FrpcTunnelEntity>> = tunnelDao.observeAllTunnels()
    val recentLogs: Flow<List<ServerLogEntity>> = logDao.observeRecentLogs()
    val globalFrpcConfig: Flow<FrpcGlobalConfig> = settingsStore.configFlow
    val frpcProcessRunning: StateFlow<Boolean> = serverEngine.frpcProcessRunning

    fun observeServer(serverId: Long): Flow<GameServerEntity?> = serverDao.observeServerById(serverId)
    fun observeTunnelsForServer(serverId: Long): Flow<List<FrpcTunnelEntity>> =
        tunnelDao.observeTunnelsForServer(serverId)
    fun observeLogsForServer(serverId: Long): Flow<List<ServerLogEntity>> =
        logDao.observeLogsForServer(serverId)

    suspend fun createServer(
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
    ): Long {
        val draft = GameServerEntity(
            name = name.trim().ifBlank { "${gameType.displayName} Server" },
            gameType = gameType.name,
            version = version.trim().ifBlank { gameType.defaultVersion },
            localPort = localPort.coerceIn(1, 65535),
            protocol = protocol.lowercase().ifBlank { gameType.defaultProtocol },
            ramMb = ramMb.coerceIn(256, 16384),
            maxPlayers = maxPlayers.coerceIn(1, 500),
            motd = motd.trim().ifBlank { "BlockHost Android Server" },
            startupCommand = startupCommand.trim(),
            frpcEnabled = enableFrpc,
            status = ServerStatus.STOPPED.name,
        )
        val serverId = serverDao.insertServer(draft)
        var createdTunnel: FrpcTunnelEntity? = null
        if (enableFrpc) {
            val tunnel = FrpcTunnelEntity(
                serverId = serverId,
                proxyName = FrpcConfigEngine.sanitizeProxyName(draft.name),
                protocol = draft.protocol,
                localIp = "127.0.0.1",
                localPort = draft.localPort,
                remotePort = frpcRemotePort.coerceIn(1, 65535),
                serverAddr = frpcServerAddr.trim(),
                serverPort = frpcServerPort.coerceIn(1, 65535),
                authToken = frpcAuthToken.trim(),
                tlsEnabled = frpcTls,
                enabled = true,
                status = if (frpcServerAddr.isBlank()) TunnelStatus.CONFIG_ONLY.name else TunnelStatus.INACTIVE.name,
            )
            val tunnelId = tunnelDao.insertTunnel(tunnel)
            createdTunnel = tunnel.copy(id = tunnelId)
        }
        val persisted = draft.copy(id = serverId)
        val dirPath = workspaceManager.initializeServerWorkspace(persisted, createdTunnel)
        serverDao.updateServer(persisted.copy(workDirPath = dirPath))

        serverEngine.appendLog(
            serverId,
            LogLevel.OK,
            "SETUP",
            "Workspace erstellt: ${gameType.displayName} auf Port ${draft.localPort}/${draft.protocol.uppercase()} (${gameType.configFileName}).",
        )
        if (createdTunnel != null) {
            serverEngine.appendLog(
                serverId,
                LogLevel.INFO,
                "FRPC",
                "Tunnel '${createdTunnel.proxyName}' angelegt (${createdTunnel.localPort} → ${createdTunnel.publicAddress}).",
            )
        }
        syncGlobalFrpcFile()
        return serverId
    }

    suspend fun updateServer(server: GameServerEntity) {
        serverDao.updateServer(server)
        workspaceManager.syncServerConfig(server)
        serverEngine.appendLog(server.id, LogLevel.INFO, "CONFIG", "Server-Einstellungen gespeichert.")
    }

    suspend fun deleteServer(serverId: Long) {
        serverEngine.stopServer(serverId)
        tunnelDao.deleteTunnelsForServer(serverId)
        logDao.clearLogsForServer(serverId)
        serverDao.deleteServerById(serverId)
        workspaceManager.deleteServerWorkspace(serverId)
        syncGlobalFrpcFile()
        syncForegroundService()
    }

    suspend fun startServer(serverId: Long): String {
        val global = settingsStore.configFlow.first()
        val msg = serverEngine.startServer(serverId, global)
        syncForegroundService()
        return msg
    }

    suspend fun stopServer(serverId: Long): String {
        val msg = serverEngine.stopServer(serverId)
        syncForegroundService()
        return msg
    }

    suspend fun restartServer(serverId: Long): String {
        serverEngine.stopServer(serverId)
        return startServer(serverId)
    }

    suspend fun stopAllServers() {
        serverEngine.stopAllServers()
        syncForegroundService()
    }

    suspend fun sendCommand(serverId: Long, command: String) {
        serverEngine.sendConsoleCommand(serverId, command)
        syncForegroundService()
    }

    suspend fun probeServerPort(serverId: Long): PortProbeResult {
        val server = serverDao.getServerById(serverId)
            ?: return PortProbeResult("127.0.0.1", 0, false, -1, "Server nicht gefunden")
        val result = FrpcConfigEngine.probeTcpEndpoint("127.0.0.1", server.localPort, 1500)
        serverDao.updateProbe(serverId, result.reachable, result.latencyMs)
        if (result.reachable && server.serverStatus != ServerStatus.ONLINE) {
            serverDao.updateStatus(
                serverId,
                ServerStatus.ONLINE.name,
                if (server.lastStartedAt > 0L) server.lastStartedAt else System.currentTimeMillis(),
            )
        } else if (!result.reachable && server.serverStatus == ServerStatus.ONLINE) {
            serverDao.updateStatus(serverId, ServerStatus.WAITING.name, server.lastStartedAt)
        }
        serverEngine.appendLog(
            serverId,
            if (result.reachable) LogLevel.OK else LogLevel.WARN,
            "PING",
            "Lokaler Check 127.0.0.1:${server.localPort} → ${result.message}",
        )
        return result
    }

    suspend fun upsertTunnel(tunnel: FrpcTunnelEntity): Long {
        val clean = tunnel.copy(
            proxyName = FrpcConfigEngine.sanitizeProxyName(tunnel.proxyName),
            serverAddr = tunnel.serverAddr.trim(),
            localIp = tunnel.localIp.trim().ifBlank { "127.0.0.1" },
            authToken = tunnel.authToken.trim(),
        )
        val id = tunnelDao.insertTunnel(clean)
        val serverId = clean.serverId
        if (serverId != null) {
            serverDao.updateFrpcEnabled(serverId, clean.enabled)
            serverEngine.appendLog(
                serverId,
                LogLevel.INFO,
                "FRPC",
                "Tunnel '${clean.proxyName}' gespeichert → ${clean.publicAddress}.",
            )
            workspaceManager.saveFile(
                serverId,
                "frpc.toml",
                FrpcConfigEngine.generateTomlForTunnel(clean.copy(id = id)),
            )
        }
        syncGlobalFrpcFile()
        return id
    }

    suspend fun deleteTunnel(tunnel: FrpcTunnelEntity) {
        tunnelDao.deleteTunnelById(tunnel.id)
        tunnel.serverId?.let { serverDao.updateFrpcEnabled(it, false) }
        syncGlobalFrpcFile()
    }

    suspend fun probeTunnel(tunnelId: Long) {
        serverEngine.probeTunnelInternal(tunnelId)
    }

    suspend fun probeAllTunnels() {
        val all = tunnelDao.getAllTunnelsOnce()
        for (t in all) {
            serverEngine.probeTunnelInternal(t.id)
        }
    }

    suspend fun updateGlobalFrpcConfig(config: FrpcGlobalConfig) {
        settingsStore.updateGlobalConfig(config)
        syncGlobalFrpcFile(config)
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        settingsStore.setDarkTheme(enabled)
    }

    suspend fun startFrpcClient(): String {
        val cfg = settingsStore.configFlow.first()
        val msg = serverEngine.startFrpcClient(cfg)
        syncForegroundService()
        return msg
    }

    fun stopFrpcClient() {
        serverEngine.stopFrpcProcess()
        // Service sync handled asynchronously if needed
    }

    suspend fun fetchAdminStatus(): Result<String> {
        val cfg = settingsStore.configFlow.first()
        return FrpcConfigEngine.fetchLocalFrpcAdminStatus(cfg.adminAddr, cfg.adminPort)
    }

    suspend fun generateAndSaveGlobalToml(): String {
        val cfg = settingsStore.configFlow.first()
        val all = tunnelDao.getAllTunnelsOnce()
        val toml = FrpcConfigEngine.generateGlobalToml(cfg, all)
        workspaceManager.saveGlobalFrpcConfig(toml)
        return toml
    }

    suspend fun saveRawGlobalToml(content: String) {
        workspaceManager.saveGlobalFrpcConfig(content)
    }

    fun getGlobalTomlPath(): String = serverEngine.getFrpcConfigPath()

    suspend fun readTelemetry(): DeviceTelemetry = telemetryReader.readTelemetry()

    suspend fun checkRuntimes(): RuntimeCheckResult {
        val cfg = settingsStore.configFlow.first()
        return telemetryReader.checkRuntimes(cfg.customBinaryPath)
    }

    suspend fun listServerFiles(serverId: Long): List<LocalFileInfo> =
        workspaceManager.listFiles(serverId)

    suspend fun readServerFile(serverId: Long, fileName: String): String =
        workspaceManager.readFile(serverId, fileName)

    suspend fun saveServerFile(serverId: Long, fileName: String, content: String): Boolean {
        val ok = workspaceManager.saveFile(serverId, fileName, content)
        if (ok) {
            serverEngine.appendLog(serverId, LogLevel.OK, "FILES", "Datei '$fileName' gespeichert.")
        }
        return ok
    }

    suspend fun importFileToServer(serverId: Long, uri: Uri, displayName: String): Result<String> {
        val res = workspaceManager.importDocument(serverId, uri, displayName)
        res.onSuccess { name ->
            serverEngine.appendLog(serverId, LogLevel.OK, "IMPORT", "Datei '$name' importiert.")
        }
        return res
    }

    suspend fun clearLogs(serverId: Long) {
        logDao.clearLogsForServer(serverId)
    }

    private suspend fun syncGlobalFrpcFile(overrideConfig: FrpcGlobalConfig? = null) {
        val cfg = overrideConfig ?: settingsStore.configFlow.first()
        val all = tunnelDao.getAllTunnelsOnce()
        val toml = FrpcConfigEngine.generateGlobalToml(cfg, all)
        workspaceManager.saveGlobalFrpcConfig(toml)
    }

    private suspend fun syncForegroundService() {
        val activeCount = serverDao.getAllServersOnce().count {
            it.serverStatus == ServerStatus.ONLINE || it.serverStatus == ServerStatus.STARTING
        }
        ServerHostService.sync(context, activeCount, serverEngine.frpcProcessRunning.value)
    }
}
