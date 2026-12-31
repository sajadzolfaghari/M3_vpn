package com.m3vpn.app.domain.repository

import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.domain.model.PingResult
import kotlinx.coroutines.flow.StateFlow

interface ConnectionRepository {
    val state: StateFlow<ConnectionState>
    val ping: StateFlow<PingResult>
}
