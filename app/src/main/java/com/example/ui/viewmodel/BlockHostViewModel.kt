package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.DeviceTelemetry
import com.example.data.model.FrpcGlobalConfig
import com.example.data.model.FrpcTunnelEntity
import com.example.data.model.GameServerEntity
import com.example.data.model.GameType
import com.example.data.model.LocalFileInfo
import com.example.data.model.RuntimeCheckResult
import com.example.data.model.ServerLogEntity
import com.example.data.model.ServerStatus
import com.example.data.repository.BlockHostRepository
import com.example.engine.FrpcConfigEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ServerFilter(val label: String) {
    ALL("Alle"),
    ONLINE("Online"),
    STOPPED("Gestoppt"),
}

data class MainUiState(
    val servers: List<GameServerEntity> = emptyList(),
    val tunnels: List<FrpcTunnelEntity> = emptyList(),
    val recentLogs: List<ServerLogEntity> = emptyList(),
    val globalFrpcConfig: FrpcGlobalConfig = FrpcGlobalConfig(),
    val frpcProcessRunning: Boolean = false,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val runtimeCheck: RuntimeCheckResult = RuntimeCheckResult(),
    val filter: ServerFilter = ServerFilter.ALL,
    val isProbingTunnels: Boolean = false,
    val adminApiStatus: String? = null,
    val globalTomlPreview: String = "",
    val globalTomlPath: String = "",
) {
    val onlineCount: Int get() = servers.count { it.serverStatus == ServerStatus.ONLINE }
    val enabledTunnelsCount: Int get() = tunnels.count { it.enabled }
    val filteredServers: List<GameServerEntity>
        get() = when (filter) {
            ServerFilter.ALL -> servers
            ServerFilter.ONLINE -> servers.filter {
                it.serverStatus == ServerStatus.ONLINE ||
                    it.serverStatus == ServerStatus.STARTING ||
                    it.serverStatus == ServerStatus.WAITING
            }
            ServerFilter.STOPPED -> servers.filter {
                it.serverStatus == ServerStatus.STOPPED || it.serverStatus == ServerStatus.ERROR
            }
        }
}

class BlockHostViewModel(
    private val repository: BlockHostRepository,
) : ViewModel() {

    private val _telemetry = MutableStateFlow(DeviceTelemetry())
    private val _runtimeCheck = MutableStateFlow(RuntimeCheckResult())
    private val _filter = MutableStateFlow(ServerFilter.ALL)
    private val _isProbingTunnels = MutableStateFlow(false)
    private val _adminApiStatus = MutableStateFlow<String?>(null)
    private val _snackbar = MutableSharedFlow<String>()
    val snackbar = _snackbar.asSharedFlow()

    val uiState: StateFlow<MainUiState> = combine(
        repository.servers,
        repository.tunnels,
        repository.recentLogs,
        repository.globalFrpcConfig,
        repository.frpcProcessRunning,
    ) { servers, tunnels, logs, config, frpcRunning ->
        MainUiState(
            servers = servers,
            tunnels = tunnels,
            recentLogs = logs,
            globalFrpcConfig = config,
            frpcProcessRunning = frpcRunning,
            globalTomlPreview = FrpcConfigEngine.generateGlobalToml(config, tunnels),
            globalTomlPath = repository.getGlobalTomlPath(),
        )
    }.combine(_telemetry) { state, tel ->
        state.copy(telemetry = tel)
    }.combine(_runtimeCheck) { state, rt ->
        state.copy(runtimeCheck = rt)
    }.combine(_filter) { state, filter ->
        state.copy(filter = filter)
    }.combine(_isProbingTunnels) { state, probing ->
        state.copy(isProbingTunnels = probing)
    }.combine(_adminApiStatus) { state, adminStatus ->
        state.copy(adminApiStatus = adminStatus)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState(globalTomlPath = repository.getGlobalTomlPath()),
    )

    init {
        refreshTelemetry()
        refreshRuntimeCheck()
        viewModelScope.launch {
            while (true) {
                delay(8_000L)
                _telemetry.value = repository.readTelemetry()
            }
        }
    }

    fun observeServer(serverId: Long) = repository.observeServer(serverId)
    fun observeTunnelsForServer(serverId: Long) = repository.observeTunnelsForServer(serverId)
    fun observeLogsForServer(serverId: Long) = repository.observeLogsForServer(serverId)

    fun setFilter(filter: ServerFilter) {
        _filter.value = filter
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            _telemetry.value = repository.readTelemetry()
        }
    }

    fun refreshRuntimeCheck() {
        viewModelScope.launch {
            _runtimeCheck.value = repository.checkRuntimes()
        }
    }

    fun createServer(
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
        onCreated: (Long) -> Unit,
    ) {
        viewModelScope.launch {
            val id = repository.createServer(
                name = name,
                gameType = gameType,
                version = version,
                localPort = localPort,
                protocol = protocol,
                ramMb = ramMb,
                maxPlayers = maxPlayers,
                motd = motd,
                startupCommand = startupCommand,
                enableFrpc = enableFrpc,
                frpcServerAddr = frpcServerAddr,
                frpcServerPort = frpcServerPort,
                frpcRemotePort = frpcRemotePort,
                frpcAuthToken = frpcAuthToken,
                frpcTls = frpcTls,
            )
            _snackbar.emit("Server erstellt")
            onCreated(id)
        }
    }

    fun startServer(serverId: Long) {
        viewModelScope.launch {
            val msg = repository.startServer(serverId)
            _snackbar.emit(msg)
        }
    }

    fun stopServer(serverId: Long) {
        viewModelScope.launch {
            val msg = repository.stopServer(serverId)
            _snackbar.emit(msg)
        }
    }

    fun restartServer(serverId: Long) {
        viewModelScope.launch {
            val msg = repository.restartServer(serverId)
            _snackbar.emit(msg)
        }
    }

    fun stopAllServers() {
        viewModelScope.launch {
            repository.stopAllServers()
            _snackbar.emit("Alle Server gestoppt")
        }
    }

    fun deleteServer(serverId: Long, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteServer(serverId)
            _snackbar.emit("Server gelöscht")
            onDeleted()
        }
    }

    fun updateServer(server: GameServerEntity) {
        viewModelScope.launch {
            repository.updateServer(server)
            _snackbar.emit("Konfiguration gespeichert")
        }
    }

    fun probeServerPort(serverId: Long) {
        viewModelScope.launch {
            val res = repository.probeServerPort(serverId)
            _snackbar.emit(res.message)
        }
    }

    fun sendConsoleCommand(serverId: Long, command: String) {
        viewModelScope.launch {
            repository.sendCommand(serverId, command)
        }
    }

    fun clearLogs(serverId: Long) {
        viewModelScope.launch {
            repository.clearLogs(serverId)
        }
    }

    fun upsertTunnel(tunnel: FrpcTunnelEntity) {
        viewModelScope.launch {
            val err = FrpcConfigEngine.validateConfig(
                serverAddr = tunnel.serverAddr,
                serverPort = tunnel.serverPort,
                localPort = tunnel.localPort,
                remotePort = tunnel.remotePort,
            )
            if (err != null) {
                _snackbar.emit(err)
                return@launch
            }
            repository.upsertTunnel(tunnel)
            _snackbar.emit("FRPC-Tunnel '${tunnel.proxyName}' gespeichert")
        }
    }

    fun deleteTunnel(tunnel: FrpcTunnelEntity) {
        viewModelScope.launch {
            repository.deleteTunnel(tunnel)
            _snackbar.emit("Tunnel entfernt")
        }
    }

    fun probeTunnel(tunnelId: Long) {
        viewModelScope.launch {
            _isProbingTunnels.value = true
            try {
                repository.probeTunnel(tunnelId)
            } finally {
                _isProbingTunnels.value = false
            }
        }
    }

    fun probeAllTunnels() {
        viewModelScope.launch {
            _isProbingTunnels.value = true
            try {
                repository.probeAllTunnels()
                _snackbar.emit("TCP-Prüfung abgeschlossen")
            } finally {
                _isProbingTunnels.value = false
            }
        }
    }

    fun saveGlobalFrpcConfig(config: FrpcGlobalConfig) {
        viewModelScope.launch {
            repository.updateGlobalFrpcConfig(config)
            refreshRuntimeCheck()
            _snackbar.emit("Globale FRPC-Einstellungen gespeichert")
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDarkTheme(enabled)
        }
    }

    fun startFrpcClient() {
        viewModelScope.launch {
            val msg = repository.startFrpcClient()
            _snackbar.emit(msg)
        }
    }

    fun stopFrpcClient() {
        repository.stopFrpcClient()
        viewModelScope.launch {
            _snackbar.emit("FRPC-Client gestoppt")
        }
    }

    fun saveRawGlobalToml(content: String) {
        viewModelScope.launch {
            repository.saveRawGlobalToml(content)
            _snackbar.emit("frpc.toml auf Gerät gespeichert")
        }
    }

    fun pollLocalFrpcAdminApi() {
        viewModelScope.launch {
            val res = repository.fetchAdminStatus()
            res.onSuccess {
                _adminApiStatus.value = it
                _snackbar.emit("Lokale FRPC Admin-API erreichbar")
            }.onFailure {
                _adminApiStatus.value = "Nicht erreichbar: ${it.message}"
                _snackbar.emit("FRPC Admin-API nicht erreichbar")
            }
        }
    }

    suspend fun listFiles(serverId: Long): List<LocalFileInfo> = repository.listServerFiles(serverId)
    suspend fun readFile(serverId: Long, fileName: String): String = repository.readServerFile(serverId, fileName)
    fun saveFile(serverId: Long, fileName: String, content: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.saveServerFile(serverId, fileName, content)
            _snackbar.emit(if (ok) "Datei gespeichert" else "Speichern fehlgeschlagen")
            onDone()
        }
    }

    fun importFile(serverId: Long, uri: Uri, displayName: String, onImported: () -> Unit) {
        viewModelScope.launch {
            val res = repository.importFileToServer(serverId, uri, displayName)
            res.onSuccess {
                _snackbar.emit("Importiert: $it")
                onImported()
            }.onFailure {
                _snackbar.emit(it.message ?: "Import fehlgeschlagen")
            }
        }
    }

    fun emitMessage(message: String) {
        viewModelScope.launch { _snackbar.emit(message) }
    }

    class Factory(private val repository: BlockHostRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BlockHostViewModel(repository) as T
        }
    }
}
