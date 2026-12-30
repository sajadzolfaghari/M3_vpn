package com.m3vpn.app.presentation.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.m3vpn.app.domain.usecase.ObserveConnectionStateUseCase
import com.m3vpn.app.presentation.home.HomeScreen
import com.m3vpn.app.presentation.home.HomeViewModel
import com.m3vpn.app.presentation.servers.ServersScreen
import com.m3vpn.app.presentation.subscription.SubscriptionScreen
import com.m3vpn.app.presentation.settings.SettingsScreen

@Composable
fun M3VpnApp(observeConnectionState: ObserveConnectionStateUseCase) {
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
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(AppDestination.HOME.route) {
                val homeViewModel: HomeViewModel = viewModel(
                    factory = HomeViewModel.factory(observeConnectionState)
                )
                val state by homeViewModel.uiState.collectAsStateWithLifecycle()
                HomeScreen(
                    state = state,
                    onBrowseServers = {
                        navigateToTopLevel(AppDestination.SERVERS)
                    }
                )
            }
            composable(AppDestination.SERVERS.route) {
                ServersScreen()
            }
            composable(AppDestination.SUBSCRIPTION.route) {
                SubscriptionScreen()
            }
            composable(AppDestination.SETTINGS.route) {
                SettingsScreen()
            }
        }
    }
}

