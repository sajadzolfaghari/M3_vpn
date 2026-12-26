package com.m3vpn.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Black = Color(0xFF000000)
private val Green = Color(0xFF00E676)
private val Gold = Color(0xFFFFC857)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Green, secondary = Gold, background = Black)) {
                Surface(color = Black, modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("M3 VPN", style = MaterialTheme.typography.headlineLarge, color = Gold)
                        Spacer(Modifier.height(24.dp))
                        Text("اتصال غیرفعال", color = Green)
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = {}, enabled = false) { Text("اتصال") }
                    }
                }
            }
        }
    }
}
