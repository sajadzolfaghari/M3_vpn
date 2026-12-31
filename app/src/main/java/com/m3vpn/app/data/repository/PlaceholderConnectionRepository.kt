package com.m3vpn.app.data.repository

import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.domain.model.PingResult
import com.m3vpn.app.domain.repository.ConnectionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class PlaceholderConnectionRepository : ConnectionRepository {
    private val mutableState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    private val mutablePing = MutableStateFlow(PingResult())
    override val state = mutableState.asStateFlow()
    override val ping = mutablePing.asStateFlow()
}