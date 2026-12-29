package com.m3vpn.app.engine
import com.m3vpn.app.domain.model.ConnectionState
import kotlinx.coroutines.flow.StateFlow
interface VpnEngine {
    val state: StateFlow<ConnectionState>
    suspend fun connect(serverId: String)
    suspend fun disconnect()
}