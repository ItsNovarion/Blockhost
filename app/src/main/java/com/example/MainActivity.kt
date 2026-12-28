package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ServerStatus
import com.example.ui.screens.CreateServerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FrpcScreen
import com.example.ui.screens.ServerDetailScreen
import com.example.ui.screens.ServersScreen
import com.example.ui.screens.SystemScreen
import com.example.ui.theme.BlockHostTheme
import com.example.ui.viewmodel.BlockHostViewModel

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_SERVERS = "servers"
private const val ROUTE_FRPC = "frpc"
private const val ROUTE_SYSTEM = "system"
private const val ROUTE_CREATE_SERVER = "create_server"
private const val ROUTE_SERVER_DETAIL = "server_detail/{serverId}"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val primaryDestinations = listOf(
    NavDestination(ROUTE_DASHBOARD, "Übersicht", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavDestination(ROUTE_SERVERS, "Server", Icons.Rounded.Dns, Icons.Outlined.Dns),
    NavDestination(ROUTE_FRPC, "FRPC", Icons.Rounded.Hub, Icons.Outlined.Hub),
    NavDestination(ROUTE_SYSTEM, "System", Icons.Rounded.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )
        val app = application as BlockHostApplication
        setContent {
            val viewModel: BlockHostViewModel = viewModel(
                factory = BlockHostViewModel.Factory(app.container.repository)
            )
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            BlockHostTheme(darkTheme = state.globalFrpcConfig.darkTheme) {
                BlockHostApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun BlockHostApp(viewModel: BlockHostViewModel) {
    val navController = rememberNavController()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showChrome = currentRoute in primaryDestinations.map { it.route }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showChrome && useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    primaryDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                )
                            },
                            label = { Text(dest.label) },
                            modifier = Modifier.testTag("nav_${dest.route}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showChrome && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            primaryDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(dest.route) {
                                            popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (currentRoute == ROUTE_SERVERS) {
                        FloatingActionButton(
                            onClick = { navController.navigate(ROUTE_CREATE_SERVER) },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_create_server"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Server erstellen")
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.padding(innerPadding),
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            state = state,
                            onCreateServer = { navController.navigate(ROUTE_CREATE_SERVER) },
                            onOpenServer = { id -> navController.navigate("server_detail/$id") },
                            onToggleServer = { server ->
                                if (server.serverStatus == ServerStatus.ONLINE || server.serverStatus == ServerStatus.WAITING) {
                                    viewModel.stopServer(server.id)
                                } else {
                                    viewModel.startServer(server.id)
                                }
                            },
                            onOpenFrpc = {
                                navController.navigate(ROUTE_FRPC) {
                                    popUpTo(ROUTE_DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            onCopyMessage = { viewModel.emitMessage(it) },
                        )
                    }
                    composable(ROUTE_SERVERS) {
                        ServersScreen(
                            state = state,
                            onFilterSelected = { viewModel.setFilter(it) },
                            onCreateServer = { navController.navigate(ROUTE_CREATE_SERVER) },
                            onOpenServer = { id -> navController.navigate("server_detail/$id") },
                            onToggleServer = { server ->
                                if (server.serverStatus == ServerStatus.ONLINE || server.serverStatus == ServerStatus.WAITING) {
                                    viewModel.stopServer(server.id)
                                } else {
                                    viewModel.startServer(server.id)
                                }
                            },
                        )
                    }
                    composable(ROUTE_FRPC) {
                        FrpcScreen(
                            state = state,
                            onAddOrUpdateTunnel = { viewModel.upsertTunnel(it) },
                            onDeleteTunnel = { viewModel.deleteTunnel(it) },
                            onProbeTunnel = { viewModel.probeTunnel(it) },
                            onProbeAll = { viewModel.probeAllTunnels() },
                            onStartFrpc = { viewModel.startFrpcClient() },
                            onStopFrpc = { viewModel.stopFrpcClient() },
                            onSaveGlobalToml = { viewModel.saveRawGlobalToml(it) },
                            onPollAdminApi = { viewModel.pollLocalFrpcAdminApi() },
                            onMessage = { viewModel.emitMessage(it) },
                        )
                    }
                    composable(ROUTE_SYSTEM) {
                        SystemScreen(
                            state = state,
                            onSaveGlobalFrpc = { viewModel.saveGlobalFrpcConfig(it) },
                            onToggleDarkTheme = { viewModel.setDarkTheme(it) },
                            onRefreshDiagnostics = {
                                viewModel.refreshTelemetry()
                                viewModel.refreshRuntimeCheck()
                                viewModel.emitMessage("Diagnose aktualisiert")
                            },
                            onStopAllServers = { viewModel.stopAllServers() },
                            onMessage = { viewModel.emitMessage(it) },
                        )
                    }
                    composable(ROUTE_CREATE_SERVER) {
                        CreateServerScreen(
                            deviceTotalRamMb = state.telemetry.totalRamMb,
                            globalFrpcConfig = state.globalFrpcConfig,
                            onBack = { navController.popBackStack() },
                            onCreate = { name, type, version, port, proto, ram, players, motd, cmd, enableFrpc, addr, fPort, rPort, token, tls ->
                                viewModel.createServer(
                                    name = name,
                                    gameType = type,
                                    version = version,
                                    localPort = port,
                                    protocol = proto,
                                    ramMb = ram,
                                    maxPlayers = players,
                                    motd = motd,
                                    startupCommand = cmd,
                                    enableFrpc = enableFrpc,
                                    frpcServerAddr = addr,
                                    frpcServerPort = fPort,
                                    frpcRemotePort = rPort,
                                    frpcAuthToken = token,
                                    frpcTls = tls,
                                    onCreated = { newId ->
                                        navController.navigate("server_detail/$newId") {
                                            popUpTo(ROUTE_CREATE_SERVER) { inclusive = true }
                                        }
                                    },
                                )
                            },
                        )
                    }
                    composable(
                        route = ROUTE_SERVER_DETAIL,
                        arguments = listOf(navArgument("serverId") { type = NavType.LongType }),
                    ) { entry ->
                        val serverId = entry.arguments?.getLong("serverId") ?: return@composable
                        ServerDetailScreen(
                            serverId = serverId,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }
}
