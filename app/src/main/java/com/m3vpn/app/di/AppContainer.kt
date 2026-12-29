package com.m3vpn.app.di
import com.m3vpn.app.data.repository.PlaceholderConnectionRepository
import com.m3vpn.app.domain.usecase.ObserveConnectionStateUseCase
class AppContainer {
    private val repository = PlaceholderConnectionRepository()
    fun observeConnectionState() = ObserveConnectionStateUseCase(repository)
}