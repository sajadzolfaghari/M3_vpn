package com.m3vpn.app.domain.repository

import com.m3vpn.app.domain.model.Subscription
import kotlinx.coroutines.flow.Flow

interface SubscriptionRepository {
    fun observeSubscriptions(): Flow<List<Subscription>>
    suspend fun addSubscription(subscription: Subscription)
    suspend fun updateSubscription(id: String, name: String, url: String)
    suspend fun deleteSubscription(id: String)
    suspend fun containsUrl(url: String): Boolean
}
