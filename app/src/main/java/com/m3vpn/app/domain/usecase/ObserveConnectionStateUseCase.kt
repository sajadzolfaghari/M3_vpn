package com.m3vpn.app.domain.usecase
import com.m3vpn.app.domain.repository.ConnectionRepository
class ObserveConnectionStateUseCase(private val repository: ConnectionRepository) {
    operator fun invoke() = repository.state
}