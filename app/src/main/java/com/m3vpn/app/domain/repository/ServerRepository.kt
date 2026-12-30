package com.m3vpn.app.domain.repository

import com.m3vpn.app.domain.model.Server
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ServerRepository {
    fun observeServers(): Flow<List<Server>>
    fun observeServerSummaries(): Flow<List<Server>> = observeServers().map { list -> list.map { it.copy(config = "") } }
    suspend fun getServer(id: String): Server?
    suspend fun saveServer(server: Server, favorite: Boolean = false, isManual: Boolean = true)
    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun deleteServer(id: String)
}
