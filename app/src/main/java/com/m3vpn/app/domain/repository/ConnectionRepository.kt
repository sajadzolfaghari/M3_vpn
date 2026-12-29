package com.m3vpn.app.domain.repository
import com.m3vpn.app.domain.model.ConnectionState
import kotlinx.coroutines.flow.StateFlow
interface ConnectionRepository {
    val state: StateFlow<ConnectionState>
}