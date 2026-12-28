package com.example.engine

import android.content.Context
import com.example.data.db.FrpcTunnelDao
import com.example.data.db.GameServerDao
import com.example.data.db.ServerLogDao
import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.LogLevel
import com.example.data.model.ServerLogEntity
import com.example.data.model.ServerStatus
import com.example.data.model.TunnelStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class LocalServerEngine(
    private val context: Context,
    private val serverDao: GameServerDao,
    private val tunnelDao: FrpcTunnelDao,
    private val logDao: ServerLogDao,
    private val workspaceManager: ServerWorkspaceManager,
    private val telemetryReader: DeviceTelemetryReader,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val runningProcesses = ConcurrentHashMap<Long, Process>()
    private val processJobs = ConcurrentHashMap<Long, Job>()
    private var frpcProcess: Process? = null
    private var frpcLogJob: Job? = null

    private val _frpcProcessRunning = MutableStateFlow(false)
    val frpcProcessRunning: StateFlow<Boolean> = _frpcProcessRunning.asStateFlow()

    suspend fun startServer(serverId: Long, globalConfig: FrpcGlobalConfig): String {
        val server = serverDao.getServerById(serverId) ?: return "Server nicht gefunden"
        if (server.serverStatus == ServerStatus.ONLINE) return "Server läuft bereits"

        serverDao.updateStatus(serverId, ServerStatus.STARTING.name, System.currentTimeMillis())
        appendLog(serverId, LogLevel.INFO, "SYSTEM", "Starte ${server.type.displayName} '${server.name}' auf Port ${server.localPort}/${server.protocol.uppercase()}…")

        workspaceManager.syncServerConfig(server)
        val probe = FrpcConfigEngine.probeTcpEndpoint("127.0.0.1", server.localPort, timeoutMs = 1200)
        serverDao.updateProbe(serverId, probe.reachable, probe.latencyMs)

        // Check if user configured a real executable startup command
        val cmd = server.startupCommand.trim()
        if (cmd.isNotBlank()) {
            val firstToken = cmd.split(Regex("\\s+")).firstOrNull().orEmpty()
            val executable = File(firstToken)
            if (executable.isAbsolute && executable.exists() && executable.canExecute()) {
                return launchNativeServerProcess(serverId, cmd)
            }
        }

        // Honest local management mode: only report ONLINE if the local port actually responds
        if (probe.reachable) {
            serverDao.updateStatus(serverId, ServerStatus.ONLINE.name, System.currentTimeMillis())
            appendLog(
                serverId,
                LogLevel.OK,
                "PORT",
                "Lokaler Dienst auf 127.0.0.1:${server.localPort} antwortet (${probe.latencyMs} ms).",
            )
        } else {
            serverDao.updateStatus(serverId, ServerStatus.WAITING.name, System.currentTimeMillis())
            appendLog(
                serverId,
                LogLevel.WARN,
                "RUNTIME",
                "Kein laufender Serverprozess auf Port ${server.localPort} gefunden. Status: Wartet.",
            )
            appendLog(
                serverId,
                LogLevel.INFO,
                "HINT",
                "BlockHost enthält keine eigene Java/Server-Binary. Starte ${server.version} z. B. in Termux auf Port ${server.localPort} und prüfe per 'ping' — oder trage in den Einstellungen einen lokalen Startbefehl ein.",
            )
        }

        val tunnel = tunnelDao.getTunnelForServer(serverId)
        if (server.frpcEnabled && tunnel != null) {
            appendLog(
                serverId,
                LogLevel.INFO,
                "FRPC",
                "Prüfe Tunnel '${tunnel.proxyName}' → ${tunnel.serverAddr}:${tunnel.serverPort} (Ziel: ${tunnel.publicAddress})",
            )
            probeTunnelInternal(tunnel.id, serverId)
        }

        return if (probe.reachable) {
            "Server '${server.name}' ist online"
        } else {
            "Wartet auf Serverprozess auf Port ${server.localPort}"
        }
    }

    private fun launchNativeServerProcess(serverId: Long, command: String): String {
        val dir = workspaceManager.getServerDir(serverId)
        val args = command.split(Regex("\\s+")).filter { it.isNotBlank() }
        return try {
            val process = ProcessBuilder(args)
                .directory(dir)
                .redirectErrorStream(true)
                .start()
            runningProcesses[serverId] = process
            val job = scope.launch {
                serverDao.updateStatus(serverId, ServerStatus.ONLINE.name, System.currentTimeMillis())
                appendLog(serverId, LogLevel.OK, "PROC", "Prozess gestartet: ${args.first()}")
                try {
                    process.inputStream.bufferedReader().forEachLine { line ->
                        scope.launch { appendLog(serverId, LogLevel.INFO, "OUT", line) }
                    }
                    val exitCode = process.waitFor()
                    appendLog(
                        serverId,
                        if (exitCode == 0) LogLevel.INFO else LogLevel.WARN,
                        "PROC",
                        "Prozess beendet (Exit-Code $exitCode).",
                    )
                } finally {
                    runningProcesses.remove(serverId)
                    serverDao.updateStatus(serverId, ServerStatus.STOPPED.name, 0L)
                }
            }
            processJobs[serverId] = job
            "Nativer Prozess gestartet"
        } catch (e: Exception) {
            scope.launch {
                appendLog(serverId, LogLevel.ERROR, "PROC", "Start fehlgeschlagen: ${e.message}")
                serverDao.updateStatus(serverId, ServerStatus.ERROR.name, 0L)
            }
            "Start fehlgeschlagen: ${e.message}"
        }
    }

    suspend fun stopServer(serverId: Long): String {
        val server = serverDao.getServerById(serverId) ?: return "Server nicht gefunden"
        serverDao.updateStatus(serverId, ServerStatus.STOPPING.name, server.lastStartedAt)
        appendLog(serverId, LogLevel.INFO, "SYSTEM", "Stoppe Server '${server.name}'…")

        runningProcesses.remove(serverId)?.let { proc ->
            withContext(Dispatchers.IO) {
                try {
                    proc.outputStream.write("stop\n".toByteArray())
                    proc.outputStream.flush()
                } catch (_: Exception) {
                }
                proc.destroy()
            }
        }
        processJobs.remove(serverId)?.cancel()

        serverDao.updateStatus(serverId, ServerStatus.STOPPED.name, 0L)
        appendLog(serverId, LogLevel.OK, "SYSTEM", "Server '${server.name}' gestoppt.")
        return "Server gestoppt"
    }

    suspend fun stopAllServers() {
        val active = serverDao.getAllServersOnce().filter {
            it.serverStatus == ServerStatus.ONLINE ||
                it.serverStatus == ServerStatus.STARTING ||
                it.serverStatus == ServerStatus.WAITING
        }
        for (s in active) {
            stopServer(s.id)
        }
        stopFrpcProcess()
    }

    suspend fun sendConsoleCommand(serverId: Long, rawCommand: String) {
        val cmd = rawCommand.trim()
        if (cmd.isBlank()) return
        appendLog(serverId, LogLevel.CMD, "USER", "> $cmd")

        val proc = runningProcesses[serverId]
        if (proc != null) {
            withContext(Dispatchers.IO) {
                try {
                    proc.outputStream.write((cmd + "\n").toByteArray())
                    proc.outputStream.flush()
                } catch (e: Exception) {
                    appendLog(serverId, LogLevel.ERROR, "STDIN", "Fehler beim Senden: ${e.message}")
                }
            }
            return
        }

        val server = serverDao.getServerById(serverId) ?: return
        when (cmd.lowercase().substringBefore(' ')) {
            "help", "?" -> {
                appendLog(
                    serverId,
                    LogLevel.INFO,
                    "HELP",
                    "Befehle: help | status | ip | ping | frpc | config | save | clear | stop",
                )
            }
            "status" -> {
                val tel = telemetryReader.readTelemetry()
                appendLog(
                    serverId,
                    LogLevel.INFO,
                    "STATUS",
                    "Status: ${server.serverStatus.label} | Port: ${server.localPort}/${server.protocol.uppercase()} | RAM-Limit: ${server.ramMb} MB | Gerät frei: ${tel.availableRamMb} MB",
                )
            }
            "ip" -> {
                val tel = telemetryReader.readTelemetry()
                val tunnel = tunnelDao.getTunnelForServer(serverId)
                val pub = tunnel?.publicAddress ?: "kein Tunnel"
                appendLog(serverId, LogLevel.INFO, "NET", "LAN: ${tel.lanIp}:${server.localPort} | Öffentlich (FRPC): $pub")
            }
            "ping" -> {
                val localProbe = FrpcConfigEngine.probeTcpEndpoint("127.0.0.1", server.localPort, 1500)
                serverDao.updateProbe(serverId, localProbe.reachable, localProbe.latencyMs)
                if (localProbe.reachable && server.serverStatus != ServerStatus.ONLINE) {
                    serverDao.updateStatus(
                        serverId,
                        ServerStatus.ONLINE.name,
                        if (server.lastStartedAt > 0L) server.lastStartedAt else System.currentTimeMillis(),
                    )
                } else if (!localProbe.reachable && server.serverStatus == ServerStatus.ONLINE && !runningProcesses.containsKey(serverId)) {
                    serverDao.updateStatus(serverId, ServerStatus.WAITING.name, server.lastStartedAt)
                }
                appendLog(
                    serverId,
                    if (localProbe.reachable) LogLevel.OK else LogLevel.WARN,
                    "PING",
                    "127.0.0.1:${server.localPort} → ${localProbe.message}",
                )
            }
            "frpc" -> {
                val tunnel = tunnelDao.getTunnelForServer(serverId)
                if (tunnel == null) {
                    appendLog(serverId, LogLevel.WARN, "FRPC", "Diesem Server ist noch kein FRPC-Tunnel zugeordnet.")
                } else {
                    probeTunnelInternal(tunnel.id, serverId)
                }
            }
            "config", "save" -> {
                workspaceManager.syncServerConfig(server)
                appendLog(serverId, LogLevel.OK, "FILES", "${server.type.configFileName} auf Gerät gespeichert.")
            }
            "clear" -> {
                logDao.clearLogsForServer(serverId)
            }
            "stop" -> {
                stopServer(serverId)
            }
            else -> {
                appendLog(
                    serverId,
                    LogLevel.WARN,
                    "CMD",
                    "Kein nativer Serverprozess aktiv — Befehl '$cmd' protokolliert. Tippe 'help' für interne Befehle.",
                )
            }
        }
    }

    suspend fun startFrpcClient(globalConfig: FrpcGlobalConfig): String {
        if (_frpcProcessRunning.value) return "FRPC-Client läuft bereits"
        val tunnels = tunnelDao.getAllTunnelsOnce()
        val toml = FrpcConfigEngine.generateGlobalToml(globalConfig, tunnels)
        val configFile = workspaceManager.saveGlobalFrpcConfig(toml)
        val runtime = telemetryReader.checkRuntimes(globalConfig.customBinaryPath)

        val binaryPath = runtime.frpcBinaryPath
        if (binaryPath == null) {
            return "Kein lokales frpc-Binary gefunden — frpc.toml gespeichert (${configFile.name}). TCP-Check & Export verfügbar."
        }

        return try {
            val proc = ProcessBuilder(binaryPath, "-c", configFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            frpcProcess = proc
            _frpcProcessRunning.value = true
            frpcLogJob = scope.launch {
                val firstServerId = serverDao.getAllServersOnce().firstOrNull()?.id ?: 0L
                appendLog(firstServerId, LogLevel.OK, "FRPC", "frpc gestartet mit ${configFile.name}")
                try {
                    proc.inputStream.bufferedReader().forEachLine { line ->
                        scope.launch { appendLog(firstServerId, LogLevel.INFO, "FRPC", line) }
                    }
                    val code = proc.waitFor()
                    appendLog(firstServerId, LogLevel.WARN, "FRPC", "frpc beendet (Exit-Code $code)")
                } finally {
                    _frpcProcessRunning.value = false
                    frpcProcess = null
                }
            }
            "FRPC-Client gestartet"
        } catch (e: Exception) {
            _frpcProcessRunning.value = false
            "FRPC Startfehler: ${e.message}"
        }
    }

    fun stopFrpcProcess() {
        frpcProcess?.destroy()
        frpcProcess = null
        frpcLogJob?.cancel()
        frpcLogJob = null
        _frpcProcessRunning.value = false
    }

    suspend fun probeTunnelInternal(tunnelId: Long, logServerId: Long? = null) {
        val tunnel = tunnelDao.getTunnelById(tunnelId) ?: return
        if (tunnel.serverAddr.isBlank()) {
            tunnelDao.updateTunnelStatus(
                id = tunnelId,
                status = TunnelStatus.CONFIG_ONLY.name,
                latencyMs = -1,
                checkedAt = System.currentTimeMillis(),
                message = "Keine FRP-Server-Adresse gesetzt",
            )
            return
        }
        tunnelDao.updateTunnelStatus(
            id = tunnelId,
            status = TunnelStatus.CONNECTING.name,
            latencyMs = tunnel.lastLatencyMs,
            checkedAt = System.currentTimeMillis(),
            message = "TCP-Check läuft…",
        )
        val probe = FrpcConfigEngine.probeTcpEndpoint(tunnel.serverAddr, tunnel.serverPort, timeoutMs = 2500)
        val nextStatus = if (probe.reachable) {
            if (_frpcProcessRunning.value) TunnelStatus.ACTIVE else TunnelStatus.REACHABLE
        } else {
            TunnelStatus.ERROR
        }
        tunnelDao.updateTunnelStatus(
            id = tunnelId,
            status = nextStatus.name,
            latencyMs = probe.latencyMs,
            checkedAt = probe.checkedAt,
            message = probe.message,
        )
        val targetLogId = logServerId ?: tunnel.serverId
        if (targetLogId != null) {
            appendLog(
                targetLogId,
                if (probe.reachable) LogLevel.OK else LogLevel.ERROR,
                "FRPC",
                "${tunnel.proxyName} (${tunnel.serverAddr}:${tunnel.serverPort}) → ${probe.message}",
            )
        }
    }

    suspend fun appendLog(serverId: Long, level: LogLevel, source: String, message: String) {
        logDao.insertLog(
            ServerLogEntity(
                serverId = serverId,
                level = level.name,
                source = source,
                message = message,
            )
        )
        logDao.trimLogsForServer(serverId)
    }

    fun getFrpcConfigPath(): String = workspaceManager.getGlobalFrpcFile().absolutePath
}
