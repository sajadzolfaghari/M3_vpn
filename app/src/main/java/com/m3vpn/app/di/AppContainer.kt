package com.m3vpn.app.di

import android.content.Context
import com.m3vpn.app.data.preferences.AppPreferencesRepository
import com.m3vpn.app.data.repository.PlaceholderConnectionRepository
import com.m3vpn.app.domain.usecase.ObserveConnectionStateUseCase

class AppContainer(context: Context) {
    private val connectionRepository = PlaceholderConnectionRepository()
    private val preferencesRepository = AppPreferencesRepository(context)

    val preferences = preferencesRepository.preferences

    fun observeConnectionState() = ObserveConnectionStateUseCase(connectionRepository)

    suspend fun setLanguage(language: String) = preferencesRepository.setLanguage(language)
    suspend fun setSelectedProfile(profile: String) = preferencesRepository.setSelectedProfile(profile)
    suspend fun setConfirmBeforeClear(enabled: Boolean) =
        preferencesRepository.setConfirmBeforeClear(enabled)
    suspend fun setSelectedServerId(serverId: String?) =
        preferencesRepository.setSelectedServerId(serverId)
}
