package com.m3vpn.app.domain.repository

import com.m3vpn.app.domain.model.Server
import kotlinx.coroutines.flow.Flow

interface ServerRepository {
    fun observeServers(): Flow<List<Server>>
    suspend fun getServer(id: String): Server?
    suspend fun saveServer(server: Server, favorite: Boolean = false, isManual: Boolean = true)
    suspend fun setFavorite(id: String, favorite: Boolean)
    suspend fun deleteServer(id: String)
}
