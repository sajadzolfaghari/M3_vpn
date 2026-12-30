package com.m3vpn.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.m3vpn.app.data.local.entity.ServerEntity
import com.m3vpn.app.data.local.relation.ServerWithSubscriptions
import kotlinx.coroutines.flow.Flow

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

    @Query("UPDATE servers SET favorite = :favorite, updatedAt = :updatedAt WHERE id = :serverId")
    suspend fun updateFavorite(serverId: String, favorite: Boolean, updatedAt: Long)

    @Query("DELETE FROM servers WHERE id = :serverId")
    suspend fun deleteById(serverId: String)

    @Transaction
    @Query("SELECT * FROM servers WHERE id = :serverId")
    suspend fun getWithSubscriptions(serverId: String): ServerWithSubscriptions?
}
