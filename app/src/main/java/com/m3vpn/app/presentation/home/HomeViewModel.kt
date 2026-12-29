package com.m3vpn.app.presentation.home
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.m3vpn.app.domain.model.AppError
import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.domain.model.persianMessage
import com.m3vpn.app.domain.usecase.ObserveConnectionStateUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
data class HomeUiState(val connection: ConnectionState = ConnectionState.Idle, val message: String = "آماده اتصال")
class HomeViewModel(observe: ObserveConnectionStateUseCase) : ViewModel() {
    val uiState = observe().map { HomeUiState(it, it.persianMessage()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState())
    companion object {
        fun factory(observe: ObserveConnectionStateUseCase): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass == HomeViewModel::class.java)
                    @Suppress("UNCHECKED_CAST")
                    return HomeViewModel(observe) as T
                }
            }
    }
}