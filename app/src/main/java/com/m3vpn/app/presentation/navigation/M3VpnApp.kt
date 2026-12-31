package com.m3vpn.app.presentation.navigation

import android.content.res.Configuration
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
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
import com.m3vpn.app.domain.model.Server
import com.m3vpn.app.presentation.home.HomeScreen
import com.m3vpn.app.presentation.home.HomeViewModel
import com.m3vpn.app.presentation.servers.ServersScreen
import com.m3vpn.app.presentation.settings.SettingsScreen
import com.m3vpn.app.presentation.subscription.SubscriptionScreen
import com.m3vpn.app.ui.theme.M3VpnTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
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

    CompositionLocalProvider(
        LocalConfiguration provides localizedConfiguration,
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection
    ) {
        M3VpnTheme {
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
                            factory = HomeViewModel.factory(container.observeConnectionState())
                        )
                        val state by homeViewModel.uiState.collectAsStateWithLifecycle()
                        val selectedServer by produceState<Server?>(
                            initialValue = null,
                            key1 = loadedPreferences.selectedServerId
                        ) {
                            value = loadedPreferences.selectedServerId?.let { id ->
                                withContext(Dispatchers.IO) { container.serverRepository.getServer(id) }
                            }
                        }
                        HomeScreen(
                            state = state,
                            selectedServerName = selectedServer?.name,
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
