package com.m3vpn.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef
import com.m3vpn.app.data.local.relation.ServerWithSubscriptions
import com.m3vpn.app.data.local.relation.SubscriptionWithServers
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerSubscriptionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addLink(link: ServerSubscriptionCrossRef): Long

    @Query("DELETE FROM server_subscription WHERE serverId = :serverId AND subscriptionId = :subscriptionId")
    suspend fun removeLink(serverId: String, subscriptionId: String)

    @Query("DELETE FROM server_subscription WHERE subscriptionId = :subscriptionId")
    suspend fun removeAllForSubscription(subscriptionId: String)

    @Query("SELECT serverId FROM server_subscription WHERE subscriptionId = :subscriptionId")
    suspend fun serverIdsForSubscription(subscriptionId: String): List<String>

    @Query("DELETE FROM servers WHERE id = :serverId AND isManual = 0 AND NOT EXISTS (SELECT 1 FROM server_subscription WHERE serverId = :serverId)")
    suspend fun deleteIfUnowned(serverId: String)

    @Query("DELETE FROM servers WHERE isManual = 0 AND NOT EXISTS (SELECT 1 FROM server_subscription WHERE serverId = servers.id)")
    suspend fun deleteAllUnownedImported(): Int

    @Transaction
    @Query("SELECT * FROM servers WHERE id = :serverId")
    fun observeServerWithSubscriptions(serverId: String): Flow<ServerWithSubscriptions?>

    @Transaction
    @Query("SELECT * FROM subscriptions WHERE id = :subscriptionId")
    fun observeSubscriptionWithServers(subscriptionId: String): Flow<SubscriptionWithServers?>
}
