package com.m3vpn.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.domain.model.PingResult
import com.m3vpn.app.domain.model.persianMessage
import com.m3vpn.app.domain.usecase.ObserveConnectionStateUseCase
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val connection: ConnectionState = ConnectionState.Idle,
    val message: String = "آماده اتصال",
    val ping: PingResult = PingResult()
)

class HomeViewModel(
    observe: ObserveConnectionStateUseCase,
    ping: StateFlow<PingResult>
) : ViewModel() {
    val uiState = combine(observe(), ping) { connection, pingResult ->
        val activePing = if (connection is ConnectionState.Connected &&
            pingResult.serverId == connection.serverId
        ) pingResult else PingResult()
        HomeUiState(connection, connection.persianMessage(), activePing)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())

    companion object {
        fun factory(
            observe: ObserveConnectionStateUseCase,
            ping: StateFlow<PingResult>
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass == HomeViewModel::class.java)
                @Suppress("UNCHECKED_CAST")
                return HomeViewModel(observe, ping) as T
            }
        }
    }
}
