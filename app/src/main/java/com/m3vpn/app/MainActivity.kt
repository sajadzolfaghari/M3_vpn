package com.m3vpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.m3vpn.app.presentation.home.HomeScreen
import com.m3vpn.app.presentation.home.HomeViewModel
import com.m3vpn.app.ui.theme.M3VpnTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as M3VpnApplication
        setContent {
            val vm: HomeViewModel = viewModel(
                factory = HomeViewModel.factory(app.container.observeConnectionState())
            )
            val state by vm.uiState.collectAsStateWithLifecycle()
            M3VpnTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    HomeScreen(state)
                }
            }
        }
    }
}
