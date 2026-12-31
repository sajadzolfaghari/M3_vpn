package com.m3vpn.app.presentation.navigation

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.VpnService
import android.os.Build
import android.text.TextUtils
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.m3vpn.app.data.preferences.AppPreferences
import com.m3vpn.app.di.AppContainer
import com.m3vpn.app.domain.model.AppError
import com.m3vpn.app.domain.model.Server
import com.m3vpn.app.domain.engine.XrayConnectionConfigurationFactory
import com.m3vpn.app.domain.engine.XrayConnectionConfigurationResult
import com.m3vpn.app.domain.engine.XrayProfileParseResult
import com.m3vpn.app.domain.engine.XrayProfileParser
import com.m3vpn.app.domain.parser.ServerConfigParser
import com.m3vpn.app.engine.vpn.AndroidVpnServiceCommands
import com.m3vpn.app.presentation.home.HomeScreen
import com.m3vpn.app.presentation.home.HomeViewModel
import com.m3vpn.app.presentation.servers.ServersScreen
import com.m3vpn.app.presentation.settings.SettingsScreen
import com.m3vpn.app.presentation.subscription.SubscriptionScreen
import com.m3vpn.app.ui.theme.M3VpnTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun M3VpnApp(container: AppContainer) {
    val preferences by container.preferences.collectAsStateWithLifecycle(
        initialValue = null
    )
    val loadedPreferences = preferences
    if (loadedPreferences == null) {
        M3VpnTheme {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
        return
    }
    val context = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val locale = remember(loadedPreferences.language) {
        when (loadedPreferences.language) {
            AppPreferences.LANGUAGE_ENGLISH -> Locale.ENGLISH
            AppPreferences.LANGUAGE_PERSIAN -> Locale("fa")
            else -> Locale.getDefault()
        }
    }
    val localizedConfiguration = remember(baseConfiguration, locale) {
        Configuration(baseConfiguration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
    }
    val localizedContext = remember(context, localizedConfiguration) {
        context.createConfigurationContext(localizedConfiguration)
    }
    val layoutDirection = if (TextUtils.getLayoutDirectionFromLocale(locale) == android.view.View.LAYOUT_DIRECTION_RTL) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }
    val scope = rememberCoroutineScope()
    var pendingConnection by remember { mutableStateOf<Pair<String, String>?>(null) }
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pending = pendingConnection
        pendingConnection = null
        if (pending != null) {
            if (result.resultCode == Activity.RESULT_OK) {
                runCatching {
                    AndroidVpnServiceCommands.start(context, pending.first, pending.second)
                }.onFailure {
                    AndroidVpnServiceCommands.reportError(
                        context, pending.first, AppError.EngineFailure
                    )
                }
            } else {
                AndroidVpnServiceCommands.reportError(
                    context, pending.first, AppError.PermissionDenied
                )
            }
        }
    }

    fun startAfterNotificationPermission(connection: Pair<String, String>) {
        val permissionIntent = VpnService.prepare(context)
        if (permissionIntent == null) {
            runCatching {
                AndroidVpnServiceCommands.start(context, connection.first, connection.second)
            }.onFailure {
                AndroidVpnServiceCommands.reportError(context, connection.first, AppError.EngineFailure)
            }
        } else {
            pendingConnection = connection
            vpnPermissionLauncher.launch(permissionIntent)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        val pending = pendingConnection
        pendingConnection = null
        if (pending != null) startAfterNotificationPermission(pending)
    }

    CompositionLocalProvider(
        LocalConfiguration provides localizedConfiguration,
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection
    ) {
        M3VpnTheme {
            LaunchedEffect(context) { AndroidVpnServiceCommands.query(context) }
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            fun navigateToTopLevel(destination: AppDestination) {
                navController.navigate(destination.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        Row(
                            modifier = Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Text(stringResource(com.m3vpn.app.R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        AppDestination.topLevel.forEach { destination ->
                            NavigationBarItem(
                                selected = currentRoute == destination.route,
                                onClick = { navigateToTopLevel(destination) },
                                icon = {},
                                label = { Text(stringResource(destination.labelRes)) },
                                alwaysShowLabel = true
                            )
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppDestination.startDestination.route,
                    modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding).clipToBounds()
                ) {
                    composable(AppDestination.HOME.route) {
                        val homeViewModel: HomeViewModel = viewModel(
                            factory = HomeViewModel.factory(
                                container.observeConnectionState(),
                                container.observePing()
                            )
                        )
                        val state by homeViewModel.uiState.collectAsStateWithLifecycle()
                        val serverSummaries by container.serverRepository.observeServerSummaries()
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val selectedServerId = loadedPreferences.selectedServerId
                        val displayedServerId = when (val connection = state.connection) {
                            is com.m3vpn.app.domain.model.ConnectionState.Connecting -> connection.serverId
                            is com.m3vpn.app.domain.model.ConnectionState.Connected -> connection.serverId
                            else -> selectedServerId
                        }
                        val displayedServer = serverSummaries.firstOrNull { it.id == displayedServerId }
                        fun requestVpnConnection() {
                            val serverId = selectedServerId ?: return
                            scope.launch {
                                val server: Server? = runCatching {
                                    withContext(Dispatchers.IO) {
                                        container.serverRepository.getServer(serverId)
                                    }
                                }.getOrNull()
                                if (server == null) {
                                    AndroidVpnServiceCommands.reportError(
                                        context, serverId, AppError.StorageFailure
                                    )
                                    return@launch
                                }
                                when (val result = XrayConnectionConfigurationFactory.create(server)) {
                                    is XrayConnectionConfigurationResult.Success -> {
                                        val connection = server.id to result.configuration.json
                                        if (Build.VERSION.SDK_INT >= 33 &&
                                            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                                            PackageManager.PERMISSION_GRANTED
                                        ) {
                                            pendingConnection = connection
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            startAfterNotificationPermission(connection)
                                        }
                                    }
                                    XrayConnectionConfigurationResult.InvalidConfig ->
                                        AndroidVpnServiceCommands.reportError(
                                            context, server.id, AppError.InvalidInput
                                        )
                                    XrayConnectionConfigurationResult.UnsupportedFeature ->
                                        AndroidVpnServiceCommands.reportError(
                                            context, server.id, AppError.UnsupportedFeature
                                        )
                                }
                            }
                        }
                        fun requestServerPing() {
                            val connectedServerId =
                                (state.connection as? com.m3vpn.app.domain.model.ConnectionState.Connected)?.serverId
                                    ?: return
                            scope.launch {
                                val server = runCatching {
                                    withContext(Dispatchers.IO) {
                                        container.serverRepository.getServer(connectedServerId)
                                    }
                                }.getOrNull()
                                if (server == null) {
                                    AndroidVpnServiceCommands.reportPingFailure(context, connectedServerId)
                                    return@launch
                                }
                                val profile = runCatching {
                                    val parsed = ServerConfigParser.parse(server.config)
                                    XrayProfileParser.parse(parsed)
                                }.getOrNull()
                                if (profile is XrayProfileParseResult.Success) {
                                    runCatching {
                                        AndroidVpnServiceCommands.ping(
                                            context, connectedServerId,
                                            profile.profile.address, profile.profile.port
                                        )
                                    }.onFailure {
                                        AndroidVpnServiceCommands.reportPingFailure(context, connectedServerId)
                                    }
                                } else {
                                    AndroidVpnServiceCommands.reportPingFailure(context, connectedServerId)
                                }
                            }
                        }
                        HomeScreen(
                            state = state,
                            selectedServerName = displayedServer?.name,
                            onConnect = ::requestVpnConnection,
                            onDisconnect = { AndroidVpnServiceCommands.stop(context) },
                            onResume = { AndroidVpnServiceCommands.resume(context) },
                            onPing = ::requestServerPing,
                            onBrowseServers = {
                                navigateToTopLevel(AppDestination.SERVERS)
                            }
                        )
                    }
                    composable(AppDestination.SERVERS.route) {
                        ServersScreen(
                            repository = container.serverRepository,
                            selectedServerId = loadedPreferences.selectedServerId,
                            onSelectServer = { serverId ->
                                scope.launch { container.setSelectedServerId(serverId) }
                            }
                        )
                    }
                    composable(AppDestination.SUBSCRIPTION.route) {
                        SubscriptionScreen(container.subscriptionRepository, container.subscriptionRefreshService)
                    }
                    composable(AppDestination.SETTINGS.route) {
                        SettingsScreen(
                            preferences = loadedPreferences,
                            onLanguageChange = { language ->
                                scope.launch { container.setLanguage(language) }
                            },
                            onProfileChange = { profile ->
                                scope.launch { container.setSelectedProfile(profile) }
                            },
                            onConfirmBeforeClearChange = { enabled ->
                                scope.launch { container.setConfirmBeforeClear(enabled) }
                            }
                        )
                    }
                }
            }
        }
    }
}
