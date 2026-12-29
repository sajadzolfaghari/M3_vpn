package com.m3vpn.app.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.m3vpn.app.ui.components.M3StatusChip
import com.m3vpn.app.ui.components.M3SurfaceCard
import com.m3vpn.app.ui.theme.M3VpnColors

/**
 * Temporary foundation screen. Full home-page behavior belongs to roadmap stage 05.
 */
@Composable
fun HomeScreen(state: HomeUiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top
    ) {
        Text(
            text = "M3 VPN",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(24.dp))
        M3SurfaceCard {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "وضعیت اتصال",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                M3StatusChip(
                    label = state.message,
                    color = when (state.connection) {
                        is com.m3vpn.app.domain.model.ConnectionState.Error -> M3VpnColors.Error
                        is com.m3vpn.app.domain.model.ConnectionState.Connected -> M3VpnColors.Primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
