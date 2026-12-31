package com.m3vpn.app.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m3vpn.app.R
import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.ui.components.M3PrimaryButton
import com.m3vpn.app.ui.components.M3SectionTitle
import com.m3vpn.app.ui.components.M3StatusChip
import com.m3vpn.app.ui.components.M3SurfaceCard
import com.m3vpn.app.ui.theme.M3VpnColors

@Composable
fun HomeScreen(
    state: HomeUiState,
    selectedServerName: String?,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onResume: () -> Unit,
    onPing: () -> Unit,
    onBrowseServers: () -> Unit
) {
    val statusLabel = when (state.connection) {
        ConnectionState.Idle -> stringResource(R.string.connection_idle)
        ConnectionState.Preparing -> stringResource(R.string.connection_preparing)
        is ConnectionState.Connecting -> stringResource(R.string.connection_connecting)
        is ConnectionState.Connected -> stringResource(R.string.connection_connected)
        is ConnectionState.Paused -> stringResource(R.string.connection_paused)
        ConnectionState.Disconnecting -> stringResource(R.string.connection_disconnecting)
        is ConnectionState.Error -> stringResource(R.string.connection_error)
    }
    val statusColor = when (state.connection) {
        is ConnectionState.Error -> M3VpnColors.Error
        is ConnectionState.Connected -> M3VpnColors.Primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val connectionDescription = when (state.connection) {
        ConnectionState.Idle -> stringResource(R.string.home_connection_idle_description)
        ConnectionState.Preparing, is ConnectionState.Connecting ->
            stringResource(R.string.home_connection_in_progress_description)
        is ConnectionState.Connected -> stringResource(R.string.home_connection_connected_description)
        is ConnectionState.Paused -> stringResource(R.string.home_connection_paused_description)
        ConnectionState.Disconnecting -> stringResource(R.string.home_connection_disconnecting_description)
        is ConnectionState.Error -> stringResource(R.string.home_connection_error_description)
    }
    val connected = state.connection is ConnectionState.Connected
    val paused = state.connection is ConnectionState.Paused
    val busy = state.connection == ConnectionState.Preparing ||
        state.connection == ConnectionState.Disconnecting ||
        state.connection is ConnectionState.Connecting

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.home_brand_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.home_brand_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        M3SurfaceCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                M3SectionTitle(text = stringResource(R.string.home_connection_title))
                M3StatusChip(label = statusLabel, color = statusColor)
                Text(
                    text = connectionDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                M3PrimaryButton(
                    text = stringResource(
                        when {
                            connected -> R.string.home_disconnect_button
                            paused -> R.string.home_resume_button
                            else -> R.string.home_connect_button
                        }
                    ),
                    onClick = when {
                        connected -> onDisconnect
                        paused -> onResume
                        else -> onConnect
                    },
                    enabled = connected || paused || (!busy && selectedServerName != null),
                    modifier = Modifier.fillMaxWidth()
                )
                if (connected) {
                    val pingLabel = when {
                        state.ping.loading -> stringResource(R.string.home_ping_loading)
                        state.ping.latencyMs != null -> stringResource(
                            R.string.home_ping_value,
                            state.ping.latencyMs
                        )
                        state.ping.failed -> stringResource(R.string.home_ping_failed)
                        else -> stringResource(R.string.home_ping_measure)
                    }
                    TextButton(
                        onClick = onPing,
                        enabled = !state.ping.loading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(pingLabel)
                    }
                }
                if (selectedServerName == null && !connected) {
                    Text(
                        text = stringResource(R.string.home_connect_unavailable_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        M3SurfaceCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                M3SectionTitle(text = stringResource(R.string.home_selected_server_title))
                Text(
                    text = selectedServerName ?: stringResource(R.string.home_no_server_selected),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.home_server_selection_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onBrowseServers) {
                    Text(stringResource(R.string.home_browse_servers))
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
    }
}
