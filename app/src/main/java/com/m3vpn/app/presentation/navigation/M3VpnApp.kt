package com.m3vpn.app.presentation.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.unit.dp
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
import com.m3vpn.app.ui.components.M3SectionTitle
import com.m3vpn.app.ui.components.M3SurfaceCard

@Composable
fun M3VpnApp(observeConnectionState: ObserveConnectionStateUseCase) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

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
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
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
                        navController.navigate(AppDestination.SERVERS.route) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppDestination.SERVERS.route) {
                PlaceholderSectionScreen(AppDestination.SERVERS)
            }
            composable(AppDestination.SUBSCRIPTION.route) {
                PlaceholderSectionScreen(AppDestination.SUBSCRIPTION)
            }
            composable(AppDestination.SETTINGS.route) {
                PlaceholderSectionScreen(AppDestination.SETTINGS)
            }
        }
    }
}

@Composable
private fun PlaceholderSectionScreen(destination: AppDestination) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        M3SectionTitle(text = stringResource(destination.titleRes))
        M3SurfaceCard {
            Text(
                text = stringResource(destination.descriptionRes),
                modifier = Modifier.padding(20.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
