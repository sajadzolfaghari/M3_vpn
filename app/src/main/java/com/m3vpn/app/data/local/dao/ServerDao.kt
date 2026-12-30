package com.m3vpn.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.m3vpn.app.data.local.entity.ServerEntity
import com.m3vpn.app.data.local.relation.ServerWithSubscriptions
import kotlinx.coroutines.flow.Flow

data class ServerListRow(val id: String, val displayName: String, val protocol: String, val favorite: Boolean, val isManual: Boolean)

@Dao
interface ServerDao {
    @Upsert
    suspend fun upsert(server: ServerEntity)

    @Query("SELECT * FROM servers WHERE id = :serverId")
    suspend fun getById(serverId: String): ServerEntity?

    @Query("SELECT * FROM servers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ServerEntity>>

    @Transaction
    @Query("SELECT * FROM servers ORDER BY createdAt DESC")
    fun observeAllWithSubscriptions(): Flow<List<ServerWithSubscriptions>>

    @Query("SELECT id, displayName, protocol, favorite, isManual FROM servers ORDER BY createdAt DESC, id ASC")
    fun observeServerList(): Flow<List<ServerListRow>>

    @Query("UPDATE servers SET favorite = :favorite, updatedAt = :updatedAt WHERE id = :serverId")
    suspend fun updateFavorite(serverId: String, favorite: Boolean, updatedAt: Long)

    @Query("DELETE FROM servers WHERE id = :serverId")
    suspend fun deleteById(serverId: String)

    @Transaction
    @Query("SELECT * FROM servers WHERE id = :serverId")
    suspend fun getWithSubscriptions(serverId: String): ServerWithSubscriptions?
}
