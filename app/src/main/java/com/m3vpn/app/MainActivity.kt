package com.m3vpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.m3vpn.app.presentation.navigation.M3VpnApp
import com.m3vpn.app.ui.theme.M3VpnTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as M3VpnApplication
        setContent {
            M3VpnTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    M3VpnApp(app.container.observeConnectionState())
                }
            }
        }
    }
}
