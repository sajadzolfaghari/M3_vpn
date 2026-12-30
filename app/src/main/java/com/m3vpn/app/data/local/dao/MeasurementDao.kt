package com.m3vpn.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.m3vpn.app.data.local.entity.MeasurementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeasurementDao {
    @Upsert
    suspend fun upsertLatest(measurement: MeasurementEntity)

    @Query("SELECT * FROM measurements WHERE serverId = :serverId ORDER BY measuredAt DESC")
    fun observeForServer(serverId: String): Flow<List<MeasurementEntity>>

    @Query("DELETE FROM measurements WHERE serverId = :serverId AND kind = :kind")
    suspend fun delete(serverId: String, kind: String)
}
