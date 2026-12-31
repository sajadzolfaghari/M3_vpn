package com.m3vpn.app.di

import android.content.Context
import com.m3vpn.app.data.subscription.SubscriptionRefreshService
import com.m3vpn.app.data.local.M3VpnDatabase
import com.m3vpn.app.data.preferences.AppPreferencesRepository
import com.m3vpn.app.data.repository.BroadcastConnectionRepository
import com.m3vpn.app.data.repository.RoomServerRepository
import com.m3vpn.app.data.repository.RoomSubscriptionRepository
import com.m3vpn.app.data.security.AndroidKeystoreSecretCipher
import com.m3vpn.app.domain.repository.ServerRepository
import com.m3vpn.app.domain.repository.SubscriptionRepository
import com.m3vpn.app.domain.usecase.ObserveConnectionStateUseCase

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val connectionRepository = BroadcastConnectionRepository(appContext)
    private val preferencesRepository = AppPreferencesRepository(appContext)
    private val database = M3VpnDatabase.create(appContext)
    private val secretCipher = AndroidKeystoreSecretCipher()

    val serverRepository: ServerRepository = RoomServerRepository(
        database.serverDao(),
        database.serverSubscriptionDao(),
        secretCipher
    )
    val subscriptionRepository: SubscriptionRepository = RoomSubscriptionRepository(
        database.subscriptionDao(),
        secretCipher,
        database
    )
    val subscriptionRefreshService = SubscriptionRefreshService(database, secretCipher)
    val preferences = preferencesRepository.preferences

    fun observeConnectionState() = ObserveConnectionStateUseCase(connectionRepository)
    fun observePing() = connectionRepository.ping

    suspend fun setLanguage(language: String) = preferencesRepository.setLanguage(language)
    suspend fun setSelectedProfile(profile: String) = preferencesRepository.setSelectedProfile(profile)
    suspend fun setConfirmBeforeClear(enabled: Boolean) =
        preferencesRepository.setConfirmBeforeClear(enabled)
    suspend fun setSelectedServerId(serverId: String?) =
        preferencesRepository.setSelectedServerId(serverId)
}
