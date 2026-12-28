package com.example

import android.app.Application
import com.example.data.db.AppDatabase
import com.example.data.preferences.FrpcSettingsStore
import com.example.data.repository.BlockHostRepository
import com.example.engine.DeviceTelemetryReader
import com.example.engine.LocalServerEngine
import com.example.engine.ServerWorkspaceManager

class AppContainer(application: Application) {
    private val database = AppDatabase.getInstance(application)
    private val settingsStore = FrpcSettingsStore(application)
    private val workspaceManager = ServerWorkspaceManager(application)
    private val telemetryReader = DeviceTelemetryReader(application)
    private val serverEngine = LocalServerEngine(
        context = application,
        serverDao = database.gameServerDao(),
        tunnelDao = database.frpcTunnelDao(),
        logDao = database.serverLogDao(),
        workspaceManager = workspaceManager,
        telemetryReader = telemetryReader,
    )

    val repository = BlockHostRepository(
        context = application,
        serverDao = database.gameServerDao(),
        tunnelDao = database.frpcTunnelDao(),
        logDao = database.serverLogDao(),
        settingsStore = settingsStore,
        workspaceManager = workspaceManager,
        telemetryReader = telemetryReader,
        serverEngine = serverEngine,
    )
}

class BlockHostApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
