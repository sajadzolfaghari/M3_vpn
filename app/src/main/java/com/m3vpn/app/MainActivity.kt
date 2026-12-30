package com.m3vpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.m3vpn.app.presentation.navigation.M3VpnApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as M3VpnApplication
        setContent {
            M3VpnApp(app.container)
        }
    }
}
