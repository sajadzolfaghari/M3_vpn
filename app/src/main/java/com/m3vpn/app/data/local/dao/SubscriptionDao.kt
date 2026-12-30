package com.m3vpn.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.m3vpn.app.data.local.entity.SubscriptionEntity
import com.m3vpn.app.data.local.relation.SubscriptionWithServers
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
    @Upsert
    suspend fun upsert(subscription: SubscriptionEntity)

    @Query("SELECT * FROM subscriptions WHERE id = :subscriptionId")
    suspend fun getById(subscriptionId: String): SubscriptionEntity?

    @Query("SELECT * FROM subscriptions ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("DELETE FROM subscriptions WHERE id = :subscriptionId")
    suspend fun deleteById(subscriptionId: String)

    @Transaction
    @Query("SELECT * FROM subscriptions WHERE id = :subscriptionId")
    suspend fun getWithServers(subscriptionId: String): SubscriptionWithServers?
}
